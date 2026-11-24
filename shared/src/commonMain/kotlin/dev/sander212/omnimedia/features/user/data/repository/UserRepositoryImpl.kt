package dev.sander212.omnimedia.features.user.data.repository

import dev.gitlive.firebase.auth.auth

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.storage.storage
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import kotlin.time.Clock

private data class CachedUserProfile(
    val profile: UserProfile,
    val cachedAtMs: Long
)

class UserRepositoryImpl : UserRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val profileCache = mutableMapOf<String, CachedUserProfile>()
    private val inFlightProfiles = mutableMapOf<String, Deferred<Result<UserProfile>>>()

    companion object {
        private const val PROFILE_CACHE_TTL_MS = 180_000L
    }

    override fun prefetchUserProfile(uid: String) {
        if (uid.isBlank()) return
        scope.launch {
            getUserProfile(uid)
        }
    }
    override suspend fun createUserProfile(uid: String, username: String, email: String): Result<Unit> {
        return try {
            val docRef = Firebase.firestore.collection("users").document(uid)
            val snapshot = docRef.get()

            if (!snapshot.exists) {
                runCatching {
                    val staleReviews = docRef.collection("reviews").get()
                    for (doc in staleReviews.documents) {
                        runCatching { doc.reference.delete() }
                    }
                }
                runCatching {
                    val staleLibrary = docRef.collection("library").get()
                    for (doc in staleLibrary.documents) {
                        runCatching { doc.reference.delete() }
                    }
                }

                val userData = mapOf(
                    "uid" to uid,
                    "username" to username,
                    "usernameLowercase" to username.trim().lowercase(),
                    "email" to email,
                    "favoriteGenres" to emptyList<Int>(),
                    "moviesCount" to 0,
                    "seriesCount" to 0,
                    "animeCount" to 0,
                    "createdAt" to FieldValue.serverTimestamp
                )
                docRef.set(userData, merge = true)
                profileCache.remove(uid)
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun updateUserProfile(
        uid: String,
        username: String,
        bio: String,
        avatarUrl: String?,
        favoriteGenres: List<Int>
    ): Result<Unit> {
        return try {
            val updates = mutableMapOf<String, Any>(
                "username" to username,
                "usernameLowercase" to username.trim().lowercase(),
                "bio" to bio,
                "favoriteGenres" to favoriteGenres.take(5)
            )
            if (avatarUrl != null) {
                updates["avatarUrl"] = avatarUrl
            }

            Firebase.firestore
                .collection("users")
                .document(uid)
                .set(updates, merge = true)

            runCatching {
                val currentAuthUser = Firebase.auth.currentUser
                if (currentAuthUser?.uid == uid) {
                    currentAuthUser.updateProfile(
                        displayName = username,
                        photoUrl = avatarUrl ?: currentAuthUser.photoURL
                    )
                }
            }

            runCatching {
                val reviewUpdates = mutableMapOf<String, Any>(
                    "username" to username
                )
                if (avatarUrl != null) {
                    reviewUpdates["userAvatarUrl"] = avatarUrl
                }
                val userReviewsSnap = Firebase.firestore
                    .collection("users")
                    .document(uid)
                    .collection("reviews")
                    .get()
                for (doc in userReviewsSnap.documents) {
                    runCatching { doc.reference.set(reviewUpdates, merge = true) }
                    val mediaKey = runCatching { doc.get<String>("mediaKey") }
                        .getOrNull()
                        ?.takeIf { it.isNotBlank() }
                        ?: doc.id
                    if (mediaKey.isNotBlank()) {
                        runCatching {
                            val mediaReviewRef = Firebase.firestore
                                .collection("media_stats")
                                .document(mediaKey)
                                .collection("reviews")
                                .document(uid)
                            if (mediaReviewRef.get().exists) {
                                mediaReviewRef.set(reviewUpdates, merge = true)
                            }
                        }
                    }
                }
            }

            profileCache.remove(uid)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun uploadAvatar(uid: String, imageBytes: ByteArray): Result<String> {
        return try {
            val userDocRef = Firebase.firestore.collection("users").document(uid)
            val existingSnap = runCatching { userDocRef.get() }.getOrNull()
            val previousAvatarPath = existingSnap?.let { doc ->
                runCatching { doc.get<String>("avatarStoragePath") }.getOrNull()?.takeIf { it.isNotBlank() }
            }
            val previousAvatarUrl = existingSnap?.let { doc ->
                runCatching { doc.get<String>("avatarUrl") }.getOrNull()?.takeIf { it.isNotBlank() }
            } ?: profileCache[uid]?.profile?.avatarUrl

            val now = Clock.System.now().toEpochMilliseconds()
            val newStoragePath = "avatars/${uid}_$now.jpg"
            val newStorageRef = Firebase.storage.reference.child(newStoragePath)

            newStorageRef.putData(imageBytes.toFirebaseData())
            val downloadUrl = newStorageRef.getDownloadUrl()

            // Persist the new storage path right away so subsequent uploads or account deletion know exact path.
            runCatching {
                userDocRef.set(mapOf("avatarStoragePath" to newStoragePath), merge = true)
            }

            // Delete old avatar files from Firebase Storage so storage never accumulates orphaned avatars.
            val pathsToDelete = buildSet {
                previousAvatarPath?.let { add(it) }
                extractOwnAvatarStoragePath(uid, previousAvatarUrl)?.let { add(it) }
                add("avatars/$uid.jpg") // Legacy fixed-name avatar path
            }.filter { it != newStoragePath }

            for (oldPath in pathsToDelete) {
                runCatching {
                    Firebase.storage.reference.child(oldPath).delete()
                }
            }

            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteUserAccountData(uid: String): Result<Unit> {
        if (uid.isBlank()) return Result.failure(Exception("User ID is empty"))
        return try {
            val firestore = Firebase.firestore
            val userDocRef = firestore.collection("users").document(uid)
            val userSnap = runCatching { userDocRef.get() }.getOrNull()

            // 1. Delete avatar(s) from Firebase Storage.
            val storedAvatarPath = userSnap?.let {
                runCatching { it.get<String>("avatarStoragePath") }.getOrNull()?.takeIf { p -> p.isNotBlank() }
            }
            val storedAvatarUrl = userSnap?.let {
                runCatching { it.get<String>("avatarUrl") }.getOrNull()?.takeIf { u -> u.isNotBlank() }
            } ?: profileCache[uid]?.profile?.avatarUrl

            val avatarPathsToDelete = buildSet {
                storedAvatarPath?.let { add(it) }
                extractOwnAvatarStoragePath(uid, storedAvatarUrl)?.let { add(it) }
                add("avatars/$uid.jpg")
            }
            for (path in avatarPathsToDelete) {
                runCatching { Firebase.storage.reference.child(path).delete() }
            }

            // 2. Delete user's library items in Firestore batches (400 per batch).
            runCatching {
                val librarySnap = userDocRef.collection("library").get()
                librarySnap.documents.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit()
                }
            }

            // 3. Remove friendship links from friends AND delete user's friends subcollection.
            runCatching {
                val friendsSnap = userDocRef.collection("friends").get()
                for (friendDoc in friendsSnap.documents) {
                    val friendUid = friendDoc.id
                    if (friendUid.isNotBlank()) {
                        runCatching {
                            firestore.collection("users")
                                .document(friendUid)
                                .collection("friends")
                                .document(uid)
                                .delete()
                        }
                    }
                }
                friendsSnap.documents.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit()
                }
            }

            // 4. Clean up outgoing friend requests on recipient users AND delete sent_requests subcollection.
            runCatching {
                val sentSnap = userDocRef.collection("sent_requests").get()
                for (sentDoc in sentSnap.documents) {
                    val targetUid = sentDoc.id
                    if (targetUid.isNotBlank()) {
                        runCatching {
                            firestore.collection("users")
                                .document(targetUid)
                                .collection("notifications")
                                .document("friend_req_$uid")
                                .delete()
                        }
                    }
                }
                sentSnap.documents.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit()
                }
            }

            // 5. Delete user's incoming notifications subcollection.
            runCatching {
                val notifSnap = userDocRef.collection("notifications").get()
                notifSnap.documents.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit()
                }
            }

            // 6. Clean up any remaining docs in users/{uid}/reviews (in case any were missed).
            runCatching {
                val leftoverReviewsSnap = userDocRef.collection("reviews").get()
                leftoverReviewsSnap.documents.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc -> batch.delete(doc.reference) }
                    batch.commit()
                }
            }

            // 7. Delete the root user profile document.
            userDocRef.delete()
            profileCache.remove(uid)
            inFlightProfiles.remove(uid)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractOwnAvatarStoragePath(uid: String, avatarUrl: String?): String? {
        if (avatarUrl.isNullOrBlank()) return null
        if (!avatarUrl.contains("firebasestorage.googleapis.com") && !avatarUrl.contains("storage.googleapis.com")) {
            return null
        }
        val marker = "/o/"
        val idx = avatarUrl.indexOf(marker)
        if (idx < 0) return null
        val encoded = avatarUrl.substring(idx + marker.length).substringBefore("?")
        val decoded = decodePercentPath(encoded)
        return decoded.takeIf { it.startsWith("avatars/$uid") }
    }

    private fun decodePercentPath(encoded: String): String {
        val sb = StringBuilder(encoded.length)
        var i = 0
        while (i < encoded.length) {
            if (encoded[i] == '%' && i + 2 < encoded.length) {
                val hex = encoded.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    sb.append(hex.toChar())
                    i += 3
                    continue
                }
            }
            sb.append(encoded[i])
            i++
        }
        return sb.toString()
    }

    override suspend fun getUserProfile(uid: String): Result<UserProfile> {
        if (uid.isBlank()) return Result.failure(Exception("User ID is empty"))
        val now = Clock.System.now().toEpochMilliseconds()
        profileCache[uid]?.let { cached ->
            if ((now - cached.cachedAtMs) < PROFILE_CACHE_TTL_MS) {
                return Result.success(cached.profile)
            }
        }
        inFlightProfiles[uid]?.let { existing ->
            if (existing.isActive) {
                return existing.await()
            }
        }

        val deferred = scope.async {
            try {
                val snapshot = Firebase.firestore.collection("users").document(uid).get()

                if (snapshot.exists) {
                    val username = try { snapshot.get<String>("username") } catch (e: Exception) { "" }
                    val email = try { snapshot.get<String>("email") } catch (e: Exception) { "" }

                    val bio = try { snapshot.get<String>("bio") } catch (e: Exception) { null }
                    val avatarUrl = try { snapshot.get<String>("avatarUrl") } catch (e: Exception) { null }

                    val favoriteGenres = try {
                        snapshot.get<List<Int>>("favoriteGenres")
                    } catch (e: Exception) {
                        try {
                            snapshot.get<List<Long>>("favoriteGenres").map { it.toInt() }
                        } catch (e2: Exception) {
                            emptyList()
                        }
                    }

                    val userProfile = UserProfile(
                        uid = uid,
                        username = username,
                        email = email,
                        bio = if (bio.isNullOrBlank()) null else bio,
                        avatarUrl = if (avatarUrl.isNullOrBlank()) null else avatarUrl,
                        favoriteGenres = favoriteGenres
                    )
                    profileCache[uid] = CachedUserProfile(
                        profile = userProfile,
                        cachedAtMs = Clock.System.now().toEpochMilliseconds()
                    )
                    Result.success(userProfile)
                } else {
                    Result.failure(Exception("Користувача не знайдено в базі даних"))
                }
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                inFlightProfiles.remove(uid)
            }
        }
        inFlightProfiles[uid] = deferred
        return deferred.await()
    }
}
