package dev.sander212.omnimedia.features.user.data.repository

import dev.sander212.omnimedia.core.utils.debugLog

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.Source
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.storage.storage
import dev.gitlive.firebase.storage.storageMetadata
import dev.sander212.omnimedia.core.network.createPlatformHttpClient
import dev.sander212.omnimedia.core.utils.AvatarUrlUtils
import dev.sander212.omnimedia.features.user.domain.model.UploadedAvatar
import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsBytes
import io.ktor.http.isSuccess
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.time.Clock

private data class CachedUserProfile(
    val profile: UserProfile,
    val cachedAtMs: Long
)

class UserRepositoryImpl : UserRepository {
    private val listenerScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _sessionEpoch = MutableStateFlow(0L)

    private val _profilesState = MutableStateFlow<Map<String, CachedUserProfile>>(emptyMap())
    private val _missingProfilesState = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val _sharedFlows = MutableStateFlow<Map<String, SharedFlow<UserProfile?>>>(emptyMap())
    private val _activeListenerUids = MutableStateFlow<Set<String>>(emptySet())

    private val inFlightMutex = Mutex()
    private val inFlightProfiles = mutableMapOf<String, Deferred<Result<UserProfile>>>()

    private val avatarHttpClient: HttpClient by lazy {
        createPlatformHttpClient {
            install(HttpTimeout) {
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
                requestTimeoutMillis = 20_000
            }
        }
    }

    companion object {
        private const val PROFILE_CACHE_TTL_MS = 30_000L
        private const val MISSING_PROFILE_TTL_MS = 30_000L
        private const val LISTENER_STOP_TIMEOUT_MS = 30_000L
        private const val MAX_AVATAR_DOWNLOAD_BYTES = 15 * 1024 * 1024
        private const val FANOUT_CHUNK_SIZE = 8
        private const val MAX_SECONDARY_SYNC_DOCS = 100
        private const val MAX_SHARED_FLOWS = 40
        private const val MAX_LISTENER_RETRIES = 5L
    }

    override fun getCachedUserProfile(uid: String): UserProfile? {
        if (uid.isBlank()) return null
        return _profilesState.value[uid]?.profile
    }

    override fun observeUserProfile(uid: String): Flow<UserProfile?> {
        if (uid.isBlank()) return flowOf(null)
        val liveFlow = getOrCreateSharedProfileFlow(uid)
        val localCacheFlow = _profilesState
            .map { it[uid]?.profile }
            .distinctUntilChanged()

        return combine(liveFlow, localCacheFlow) { liveProfile, cachedProfile ->
            when {
                liveProfile == null -> cachedProfile
                cachedProfile == null -> liveProfile
                cachedProfile.updatedAt > liveProfile.updatedAt -> cachedProfile
                else -> liveProfile
            }
        }.distinctUntilChanged()
    }

    override fun prefetchUserProfile(uid: String) {
        if (uid.isBlank()) return
        backgroundScope.launch {
            getUserProfile(uid)
        }
    }

    override fun seedCachedProfile(profile: UserProfile) {
        if (profile.uid.isBlank()) return
        val now = Clock.System.now().toEpochMilliseconds()
        _profilesState.update { current ->
            val existing = current[profile.uid]?.profile
            // Never overwrite a richer / newer local profile with partial directory data.
            val merged = if (existing != null && existing.updatedAt > profile.updatedAt) {
                existing
            } else if (existing != null) {
                existing.copy(
                    username = profile.username.ifBlank { existing.username },
                    avatarUrl = profile.avatarUrl ?: existing.avatarUrl,
                    moviesCount = profile.moviesCount ?: existing.moviesCount,
                    seriesCount = profile.seriesCount ?: existing.seriesCount,
                    animeCount = profile.animeCount ?: existing.animeCount,
                    bio = profile.bio ?: existing.bio,
                    favoriteGenres = profile.favoriteGenres.ifEmpty { existing.favoriteGenres },
                    avatarStoragePath = profile.avatarStoragePath ?: existing.avatarStoragePath,
                    updatedAt = maxOf(existing.updatedAt, profile.updatedAt)
                )
            } else {
                profile
            }
            current + (profile.uid to CachedUserProfile(merged, now))
        }
        _missingProfilesState.update { it - profile.uid }
    }

    override fun clearLocalCache() {
        _sessionEpoch.update { it + 1L }
        backgroundScope.coroutineContext.cancelChildren()
        _profilesState.value = emptyMap()
        _missingProfilesState.value = emptyMap()
        _sharedFlows.value = emptyMap()
        _activeListenerUids.value = emptySet()
        listenerScope.launch {
            inFlightMutex.withLock {
                inFlightProfiles.values.forEach { it.cancel() }
                inFlightProfiles.clear()
            }
        }
    }

    override suspend fun createUserProfile(uid: String, username: String, email: String): Result<Unit> {
        return try {
            val docRef = Firebase.firestore.collection("users").document(uid)
            val snapshot = docRef.get()

            if (!snapshot.exists) {
                runCatching {
                    val staleReviews = docRef.collection("reviews").get()
                    staleReviews.documents.chunked(400).forEach { chunk ->
                        val batch = Firebase.firestore.batch()
                        chunk.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit()
                    }
                }
                runCatching {
                    val staleLibrary = docRef.collection("library").get()
                    staleLibrary.documents.chunked(400).forEach { chunk ->
                        val batch = Firebase.firestore.batch()
                        chunk.forEach { doc -> batch.delete(doc.reference) }
                        batch.commit()
                    }
                }

                val now = Clock.System.now().toEpochMilliseconds()
                val userData = mapOf(
                    "uid" to uid,
                    "username" to username,
                    "usernameLowercase" to username.trim().lowercase(),
                    "favoriteGenres" to emptyList<Int>(),
                    "moviesCount" to 0,
                    "seriesCount" to 0,
                    "animeCount" to 0,
                    "updatedAt" to now,
                    "createdAt" to FieldValue.serverTimestamp
                )
                docRef.set(userData, merge = true)
                putInCache(
                    UserProfile(
                        uid = uid,
                        username = username,
                        email = email,
                        bio = null,
                        avatarUrl = null,
                        favoriteGenres = emptyList(),
                        moviesCount = 0,
                        seriesCount = 0,
                        animeCount = 0,
                        updatedAt = now
                    ),
                    now
                )
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun uploadAvatar(uid: String, imageBytes: ByteArray): Result<UploadedAvatar> {
        if (uid.isBlank()) return Result.failure(IllegalArgumentException("User ID is empty"))
        if (imageBytes.isEmpty()) return Result.failure(IllegalArgumentException("Avatar image is empty"))

        return withContext(Dispatchers.Default) {
            try {
                val metadata = storageMetadata {
                    contentType = "image/jpeg"
                    cacheControl = "public, max-age=31536000"
                }
                val now = Clock.System.now().toEpochMilliseconds()
                val versionedPath = "avatars/${uid}_$now.jpg"
                val firebaseData = imageBytes.toFirebaseData()

                val uploaded = try {
                    uploadToPath(versionedPath, firebaseData, metadata)
                } catch (primaryError: Exception) {
                    if (isStorageAuthorizationError(primaryError)) {
                        // Graceful fallback if Firebase Storage rules restrict filenames to avatars/{uid}.jpg.
                        val legacyPath = "avatars/$uid.jpg"
                        debugLog("OMNIMEDIA_AVATAR_UPLOAD_FALLBACK") {
                            "versioned path rejected (${primaryError.message}), trying $legacyPath"
                        }
                        uploadToPath(legacyPath, firebaseData, metadata)
                    } else {
                        throw primaryError
                    }
                }

                Result.success(uploaded)
            } catch (e: Exception) {
                debugLog("OMNIMEDIA_AVATAR_UPLOAD_ERROR") { "${e.message}" }
                Result.failure(e)
            }
        }
    }

    override suspend fun fetchAvatarBytes(url: String): Result<ByteArray> {
        if (url.isBlank() || AvatarUrlUtils.isFallbackAvatarUrl(url)) {
            return Result.failure(IllegalArgumentException("No custom avatar available"))
        }
        return withContext(Dispatchers.Default) {
            try {
                val response = avatarHttpClient.get(url)
                if (!response.status.isSuccess()) {
                    return@withContext Result.failure(Exception("Failed to download avatar (HTTP ${response.status.value})"))
                }
                val bytes = response.bodyAsBytes()
                if (bytes.isEmpty() || bytes.size > MAX_AVATAR_DOWNLOAD_BYTES) {
                    return@withContext Result.failure(Exception("Invalid avatar image size"))
                }
                Result.success(bytes)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    override suspend fun updateUserProfile(
        uid: String,
        username: String,
        bio: String,
        avatarUrl: String?,
        avatarStoragePath: String?,
        favoriteGenres: List<Int>
    ): Result<UserProfile> {
        if (uid.isBlank()) return Result.failure(IllegalArgumentException("User ID is empty"))
        val cleanUsername = username.trim()
        if (cleanUsername.isBlank()) return Result.failure(IllegalArgumentException("Fields cannot be empty"))
        val cleanBio = bio.trim()
        val cleanGenres = favoriteGenres.distinct().take(5)

        val userDocRef = Firebase.firestore.collection("users").document(uid)

        // Resolve previous state from cache first (0ms); only read Firestore when replacing avatar on a cold cache.
        var existingProfile = _profilesState.value[uid]?.profile
        if (avatarUrl != null && (existingProfile == null || existingProfile.avatarStoragePath == null)) {
            val snap = runCatching { userDocRef.get() }.getOrNull()
            if (snap != null && snap.exists) {
                existingProfile = parseUserProfile(uid, snap)
            }
        }

        val previousAvatarPath = existingProfile?.avatarStoragePath
        val previousAvatarUrl = existingProfile?.avatarUrl

        val now = Clock.System.now().toEpochMilliseconds()
        val updates = mutableMapOf<String, Any>(
            "username" to cleanUsername,
            "usernameLowercase" to cleanUsername.lowercase(),
            "bio" to cleanBio,
            "favoriteGenres" to cleanGenres,
            "email" to FieldValue.delete,
            "updatedAt" to now
        )
        if (avatarUrl != null) {
            updates["avatarUrl"] = avatarUrl
        }
        if (avatarStoragePath != null) {
            updates["avatarStoragePath"] = avatarStoragePath
        }

        try {
            userDocRef.set(updates, merge = true)
        } catch (e: Exception) {
            // Roll back newly uploaded Storage object so a failed profile save never leaks orphans.
            if (avatarStoragePath != null &&
                avatarStoragePath != previousAvatarPath &&
                AvatarUrlUtils.isOwnAvatarPath(uid, avatarStoragePath)
            ) {
                backgroundScope.launch {
                    runCatching { Firebase.storage.reference.child(avatarStoragePath).delete() }
                }
            }
            return Result.failure(e)
        }

        val resolvedAvatarUrl = avatarUrl ?: existingProfile?.avatarUrl
        val resolvedStoragePath = avatarStoragePath ?: existingProfile?.avatarStoragePath
        val updatedProfile = UserProfile(
            uid = uid,
            username = cleanUsername,
            email = existingProfile?.email ?: Firebase.auth.currentUser?.email.orEmpty(),
            bio = cleanBio.ifBlank { null },
            avatarUrl = resolvedAvatarUrl,
            favoriteGenres = cleanGenres,
            avatarStoragePath = resolvedStoragePath,
            moviesCount = existingProfile?.moviesCount,
            seriesCount = existingProfile?.seriesCount,
            animeCount = existingProfile?.animeCount,
            updatedAt = now
        )

        // Immediately publish into unified reactive cache so all UI screens update in 0ms.
        putInCache(updatedProfile, now)

        val usernameChanged = existingProfile == null || existingProfile.username != cleanUsername
        val avatarChanged = avatarUrl != null && avatarUrl != previousAvatarUrl

        // Run secondary storage cleanup & denormalized sync off the critical path so Save finishes fast.
        if (avatarUrl != null) {
            val pathsToDelete = collectOldAvatarPathsToDelete(
                uid = uid,
                previousAvatarPath = previousAvatarPath,
                previousAvatarUrl = previousAvatarUrl,
                currentStoragePath = avatarStoragePath,
                currentAvatarUrl = avatarUrl
            )
            if (pathsToDelete.isNotEmpty()) {
                backgroundScope.launch {
                    deleteStoragePathsSafely(pathsToDelete)
                }
            }
        }

        if (usernameChanged || avatarChanged) {
            backgroundScope.launch {
                syncSecondaryProfileCopies(
                    uid = uid,
                    username = cleanUsername,
                    avatarUrl = resolvedAvatarUrl
                )
            }
        }

        return Result.success(updatedProfile)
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
            } ?: _profilesState.value[uid]?.profile?.avatarStoragePath
            val storedAvatarUrl = userSnap?.let {
                runCatching { it.get<String>("avatarUrl") }.getOrNull()?.takeIf { u -> u.isNotBlank() }
            } ?: _profilesState.value[uid]?.profile?.avatarUrl

            val avatarPathsToDelete = buildSet {
                storedAvatarPath?.takeIf { AvatarUrlUtils.isOwnAvatarPath(uid, it) }?.let { add(it) }
                AvatarUrlUtils.extractOwnAvatarStoragePath(uid, storedAvatarUrl)?.let { add(it) }
                add("avatars/$uid.jpg")
            }
            deleteStoragePathsSafely(avatarPathsToDelete)

            // 2. Delete user's library items in Firestore batches (400 per batch).
            val librarySnap = userDocRef.collection("library").get()
            librarySnap.documents.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit()
            }

            // 3. Remove friendship links from friends (best-effort) AND delete user's own friends subcollection.
            val friendsSnap = userDocRef.collection("friends").get()
            friendsSnap.documents.chunked(FANOUT_CHUNK_SIZE).forEach { chunk ->
                coroutineScope {
                    chunk.map { friendDoc ->
                        async {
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
                    }.awaitAll()
                }
            }
            friendsSnap.documents.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit()
            }

            // 4. Clean up outgoing friend requests on recipient users (best-effort) AND delete sent_requests subcollection.
            val sentSnap = userDocRef.collection("sent_requests").get()
            sentSnap.documents.chunked(FANOUT_CHUNK_SIZE).forEach { chunk ->
                coroutineScope {
                    chunk.map { sentDoc ->
                        async {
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
                    }.awaitAll()
                }
            }
            sentSnap.documents.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit()
            }

            // 5. Delete user's incoming notifications subcollection.
            val notifSnap = userDocRef.collection("notifications").get()
            notifSnap.documents.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit()
            }

            // 6. Clean up any remaining docs in users/{uid}/reviews (in case any were missed).
            val leftoverReviewsSnap = userDocRef.collection("reviews").get()
            leftoverReviewsSnap.documents.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { doc -> batch.delete(doc.reference) }
                batch.commit()
            }

            // 7. Delete the root user profile document and clear caches.
            userDocRef.delete()
            clearLocalCache()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getUserProfile(uid: String, forceRefresh: Boolean): Result<UserProfile> {
        if (uid.isBlank()) return Result.failure(Exception("User ID is empty"))
        val now = Clock.System.now().toEpochMilliseconds()

        if (!forceRefresh) {
            val cached = _profilesState.value[uid]
            if (cached != null) {
                val isLiveObserved = uid in _activeListenerUids.value
                val isWithinTtl = (now - cached.cachedAtMs) < PROFILE_CACHE_TTL_MS
                if (isLiveObserved || isWithinTtl) {
                    return Result.success(cached.profile)
                }
            } else {
                val missingAt = _missingProfilesState.value[uid]
                if (missingAt != null && (now - missingAt) < MISSING_PROFILE_TTL_MS) {
                    return Result.failure(UserProfileNotFoundException())
                }
            }
        }

        val requestEpoch = _sessionEpoch.value
        val deferred = inFlightMutex.withLock {
            val existing = inFlightProfiles[uid]
            if (!forceRefresh && existing != null && existing.isActive) {
                existing
            } else {
                backgroundScope.async {
                    try {
                        val docRef = Firebase.firestore.collection("users").document(uid)
                        val snapshot = if (forceRefresh) {
                            runCatching { docRef.get(Source.SERVER) }
                                .getOrElse { docRef.get(Source.DEFAULT) }
                        } else {
                            docRef.get()
                        }

                        if (snapshot.exists) {
                            val userProfile = parseUserProfile(uid, snapshot)
                            if (_sessionEpoch.value == requestEpoch) {
                                putInCache(userProfile, Clock.System.now().toEpochMilliseconds())
                            }
                            Result.success(userProfile)
                        } else {
                            if (_sessionEpoch.value == requestEpoch) {
                                markProfileMissing(uid)
                            }
                            Result.failure(UserProfileNotFoundException())
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        _profilesState.value[uid]?.let { stale ->
                            Result.success(stale.profile)
                        } ?: Result.failure(e)
                    } finally {
                        inFlightMutex.withLock {
                            inFlightProfiles.remove(uid)
                        }
                    }
                }.also { created ->
                    inFlightProfiles[uid] = created
                }
            }
        }

        return deferred.await()
    }

    private suspend fun uploadToPath(
        storagePath: String,
        data: dev.gitlive.firebase.storage.Data,
        metadata: dev.gitlive.firebase.storage.FirebaseStorageMetadata
    ): UploadedAvatar {
        val ref = Firebase.storage.reference.child(storagePath)
        ref.putData(data, metadata)
        val downloadUrl = ref.getDownloadUrl()
        return UploadedAvatar(
            downloadUrl = downloadUrl,
            storagePath = storagePath
        )
    }

    private fun isStorageAuthorizationError(error: Throwable): Boolean {
        val msg = error.message?.lowercase().orEmpty()
        return msg.contains("permission") ||
            msg.contains("unauthorized") ||
            msg.contains("not authorized") ||
            msg.contains("forbidden") ||
            msg.contains("403")
    }

    private fun collectOldAvatarPathsToDelete(
        uid: String,
        previousAvatarPath: String?,
        previousAvatarUrl: String?,
        currentStoragePath: String?,
        currentAvatarUrl: String?
    ): Set<String> {
        val currentExtractedPath = AvatarUrlUtils.extractOwnAvatarStoragePath(uid, currentAvatarUrl)
        return buildSet {
            previousAvatarPath?.takeIf { AvatarUrlUtils.isOwnAvatarPath(uid, it) }?.let { add(it) }
            AvatarUrlUtils.extractOwnAvatarStoragePath(uid, previousAvatarUrl)?.let { add(it) }
            if (previousAvatarPath == null &&
                previousAvatarUrl != null &&
                previousAvatarUrl.contains("firebase", ignoreCase = true)
            ) {
                add("avatars/$uid.jpg")
            }
        }.filterNot { path ->
            path == currentStoragePath || path == currentExtractedPath
        }.toSet()
    }

    private suspend fun deleteStoragePathsSafely(paths: Collection<String>) {
        if (paths.isEmpty()) return
        coroutineScope {
            paths.map { path ->
                async {
                    val firstAttempt = runCatching {
                        Firebase.storage.reference.child(path).delete()
                    }
                    firstAttempt.onFailure { error ->
                        val msg = error.message?.lowercase().orEmpty()
                        val isNotFound = msg.contains("not found") ||
                            msg.contains("does not exist") ||
                            msg.contains("404") ||
                            msg.contains("object_not_found")
                        if (!isNotFound) {
                            delay(1_500L)
                            runCatching {
                                Firebase.storage.reference.child(path).delete()
                            }.onFailure { retryError ->
                                debugLog("OMNIMEDIA_AVATAR_DELETE_WARN") { "failed to delete $path: ${retryError.message}" }
                            }
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun syncSecondaryProfileCopies(
        uid: String,
        username: String,
        avatarUrl: String?
    ) {
        coroutineScope {
            // 1. Sync Firebase Auth user profile.
            launch {
                runCatching {
                    val currentAuthUser = Firebase.auth.currentUser
                    if (currentAuthUser?.uid == uid) {
                        currentAuthUser.updateProfile(
                            displayName = username,
                            photoUrl = avatarUrl ?: currentAuthUser.photoURL
                        )
                    }
                }
            }

            // 2. Sync denormalized review docs (batched for user's own reviews + parallel for media_stats).
            launch {
                runCatching {
                    val firestore = Firebase.firestore
                    val reviewUpdates = mutableMapOf<String, Any>("username" to username)
                    if (avatarUrl != null) {
                        reviewUpdates["userAvatarUrl"] = avatarUrl
                    }
                    val userReviewsSnap = firestore
                        .collection("users")
                        .document(uid)
                        .collection("reviews")
                        .limit(MAX_SECONDARY_SYNC_DOCS)
                        .get()

                    if (userReviewsSnap.documents.isNotEmpty()) {
                        userReviewsSnap.documents.chunked(400).forEach { chunk ->
                            val batch = firestore.batch()
                            chunk.forEach { doc -> batch.set(doc.reference, reviewUpdates, merge = true) }
                            runCatching { batch.commit() }
                        }

                        val mediaKeys = userReviewsSnap.documents.mapNotNull { doc ->
                            runCatching { doc.get<String>("mediaKey") }
                                .getOrNull()
                                ?.takeIf { it.isNotBlank() }
                                ?: doc.id.takeIf { it.isNotBlank() }
                        }.distinct()

                        mediaKeys.chunked(FANOUT_CHUNK_SIZE).forEach { chunk ->
                            coroutineScope {
                                chunk.map { mediaKey ->
                                    async {
                                        runCatching {
                                            val mediaReviewRef = firestore
                                                .collection("media_stats")
                                                .document(mediaKey)
                                                .collection("reviews")
                                                .document(uid)
                                            if (mediaReviewRef.get().exists) {
                                                mediaReviewRef.set(reviewUpdates, merge = true)
                                            }
                                        }
                                    }
                                }.awaitAll()
                            }
                        }
                    }
                }
            }

            // 3. Sync denormalized fallback fields on friends' subcollection docs (only if still friends).
            launch {
                runCatching {
                    val firestore = Firebase.firestore
                    val friendsSnap = firestore
                        .collection("users")
                        .document(uid)
                        .collection("friends")
                        .limit(MAX_SECONDARY_SYNC_DOCS)
                        .get()

                    if (friendsSnap.documents.isNotEmpty()) {
                        val friendUpdates = mutableMapOf<String, Any>("username" to username)
                        if (avatarUrl != null) {
                            friendUpdates["avatarUrl"] = avatarUrl
                        }
                        friendsSnap.documents.chunked(FANOUT_CHUNK_SIZE).forEach { chunk ->
                            coroutineScope {
                                chunk.map { doc ->
                                    async {
                                        val friendUid = doc.id
                                        if (friendUid.isNotBlank()) {
                                            runCatching {
                                                val reverseRef = firestore
                                                    .collection("users")
                                                    .document(friendUid)
                                                    .collection("friends")
                                                    .document(uid)
                                                if (reverseRef.get().exists) {
                                                    reverseRef.set(friendUpdates, merge = true)
                                                }
                                            }
                                        }
                                    }
                                }.awaitAll()
                            }
                        }
                    }
                }
            }
        }
    }

    private fun getOrCreateSharedProfileFlow(uid: String): SharedFlow<UserProfile?> {
        _sharedFlows.value[uid]?.let { return it }
        val created = createSharedProfileFlow(uid)
        var winner: SharedFlow<UserProfile?> = created
        _sharedFlows.update { current ->
            val existing = current[uid]
            if (existing != null) {
                winner = existing
                current
            } else {
                winner = created
                val next = current.toMutableMap()
                if (next.size >= MAX_SHARED_FLOWS) {
                    val currentAuthUid = Firebase.auth.currentUser?.uid
                    val active = _activeListenerUids.value
                    val evictKey = next.keys.firstOrNull { it != currentAuthUid && it !in active }
                        ?: next.keys.firstOrNull { it != currentAuthUid }
                    if (evictKey != null) next.remove(evictKey)
                }
                next[uid] = created
                next
            }
        }
        return winner
    }

    private fun createSharedProfileFlow(uid: String): SharedFlow<UserProfile?> {
        val flowEpoch = _sessionEpoch.value
        return Firebase.firestore
            .collection("users")
            .document(uid)
            .snapshots(includeMetadataChanges = true)
            .transform { snapshot ->
                if (snapshot.exists) {
                    val parsed = parseUserProfile(uid, snapshot)
                    val now = Clock.System.now().toEpochMilliseconds()
                    val existing = _profilesState.value[uid]?.profile
                    if (existing == null || parsed.updatedAt >= existing.updatedAt) {
                        if (_sessionEpoch.value == flowEpoch) {
                            putInCache(parsed, now)
                        }
                        emit(parsed)
                    } else {
                        emit(existing)
                    }
                } else if (!snapshot.metadata.isFromCache) {
                    if (_sessionEpoch.value == flowEpoch) {
                        markProfileMissing(uid)
                    }
                    emit(null)
                }
            }
            .distinctUntilChanged()
            .onStart {
                if (_sessionEpoch.value == flowEpoch) {
                    _activeListenerUids.update { it + uid }
                    _profilesState.value[uid]?.profile?.let { emit(it) }
                }
            }
            .retryWhen { cause, attempt ->
                if (cause is CancellationException || attempt >= MAX_LISTENER_RETRIES || _sessionEpoch.value != flowEpoch) {
                    false
                } else {
                    delay(1_000L * (1L shl attempt.toInt().coerceAtMost(4)))
                    true
                }
            }
            .catch {
                emit(_profilesState.value[uid]?.profile)
            }
            .onCompletion {
                _activeListenerUids.update { it - uid }
            }
            .shareIn(
                scope = listenerScope,
                started = SharingStarted.WhileSubscribed(
                    stopTimeoutMillis = LISTENER_STOP_TIMEOUT_MS,
                    replayExpirationMillis = LISTENER_STOP_TIMEOUT_MS
                ),
                replay = 1
            )
    }

    private fun putInCache(profile: UserProfile, timestampMs: Long) {
        _profilesState.update { current ->
            current + (profile.uid to CachedUserProfile(profile, timestampMs))
        }
        _missingProfilesState.update { it - profile.uid }
    }

    private fun markProfileMissing(uid: String) {
        val now = Clock.System.now().toEpochMilliseconds()
        _profilesState.update { it - uid }
        _missingProfilesState.update { it + (uid to now) }
    }

    private fun parseUserProfile(uid: String, snapshot: DocumentSnapshot): UserProfile {
        val username = runCatching { snapshot.get<String>("username") }.getOrNull().orEmpty()
        val email = if (Firebase.auth.currentUser?.uid == uid) {
            Firebase.auth.currentUser?.email.orEmpty()
        } else {
            ""
        }
        val bio = runCatching { snapshot.get<String>("bio") }.getOrNull()?.takeIf { it.isNotBlank() }
        val avatarUrl = runCatching { snapshot.get<String>("avatarUrl") }.getOrNull()?.takeIf { it.isNotBlank() }
        val avatarStoragePath = runCatching { snapshot.get<String>("avatarStoragePath") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        val favoriteGenres = runCatching {
            snapshot.get<List<Int>>("favoriteGenres")
        }.getOrElse {
            runCatching {
                snapshot.get<List<Long>>("favoriteGenres").map { it.toInt() }
            }.getOrDefault(emptyList())
        }
        val moviesCount = readOptionalInt(snapshot, "moviesCount")
        val seriesCount = readOptionalInt(snapshot, "seriesCount")
        val animeCount = readOptionalInt(snapshot, "animeCount")
        val updatedAt = runCatching { snapshot.get<Long>("updatedAt") }.getOrDefault(0L)

        return UserProfile(
            uid = uid,
            username = username,
            email = email,
            bio = bio,
            avatarUrl = avatarUrl,
            favoriteGenres = favoriteGenres,
            avatarStoragePath = avatarStoragePath,
            moviesCount = moviesCount,
            seriesCount = seriesCount,
            animeCount = animeCount,
            updatedAt = updatedAt
        )
    }

    private fun readOptionalInt(doc: DocumentSnapshot, field: String): Int? {
        return runCatching { doc.get<Int>(field) }.getOrNull()
            ?: runCatching { doc.get<Long>(field).toInt() }.getOrNull()
    }
}

class UserProfileNotFoundException : Exception("Користувача не знайдено в базі даних")
