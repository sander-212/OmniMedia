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
            val storageRef = Firebase.storage.reference.child("avatars/$uid.jpg")

            storageRef.putData(imageBytes.toFirebaseData())

            val downloadUrl = storageRef.getDownloadUrl()

            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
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
