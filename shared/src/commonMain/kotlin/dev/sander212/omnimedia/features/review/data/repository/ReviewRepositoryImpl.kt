package dev.sander212.omnimedia.features.review.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.Direction
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.model.OmniRatingSummary
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.user.data.repository.UserProfileNotFoundException
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt
import kotlin.time.Clock

@Serializable
data class MediaStatsDto(
    val mediaKey: String = "",
    val mediaId: Int = 0,
    val mediaType: String = "MOVIE",
    val isMovie: Boolean? = null,
    val ratingSum: Long = 0L,
    val voteCount: Int = 0,
    val averageRating: Double = 0.0,
    val updatedAt: Long = 0L
)

@Serializable
data class ReviewDto(
    val id: String = "",
    val mediaKey: String = "",
    val mediaId: Int = 0,
    val mediaType: String = "MOVIE",
    val isMovie: Boolean? = null,
    val mediaTitle: String = "",
    val mediaYear: String = "",
    val posterUrl: String = "",
    val userId: String = "",
    val username: String = "",
    val userAvatarUrl: String? = null,
    val rating: Int = 0,
    val text: String = "",
    val containsSpoilers: Boolean = false,
    val likesCount: Int = 0,
    val likedBy: List<String> = emptyList(),
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

private data class ResolvedUserSnippet(
    val exists: Boolean,
    val username: String?,
    val avatarUrl: String?
)

private data class CachedUserReviews(
    val reviews: List<MediaReview>,
    val version: Long,
    val cachedAtMs: Long
)

private sealed interface ReviewLikeTxResult {
    data class Updated(val dto: ReviewDto, val isLikedNow: Boolean) : ReviewLikeTxResult
    data object NotFound : ReviewLikeTxResult
}

class ReviewRepositoryImpl(
    private val userRepository: UserRepository
) : ReviewRepository {
    private val firestore = Firebase.firestore
    private val auth = Firebase.auth
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _mediaRatingsFlow = MutableStateFlow<Map<String, String>>(emptyMap())
    override val mediaRatingsFlow: StateFlow<Map<String, String>> = _mediaRatingsFlow.asStateFlow()

    private val _reviewsVersion = MutableStateFlow(0L)
    override val reviewsVersion: StateFlow<Long> = _reviewsVersion.asStateFlow()

    private var hasLoadedInitialRatings = false
    private var lastRatingsRefreshMs = 0L
    private val userReviewsCache = linkedMapOf<String, CachedUserReviews>()
    private val inFlightUserReviews = mutableMapOf<String, Deferred<Result<List<MediaReview>>>>()

    companion object {
        private const val RATINGS_REFRESH_COOLDOWN_MS = 120_000L
        private const val USER_REVIEWS_CACHE_TTL_MS = 180_000L
        private const val MEDIA_STATS_INITIAL_LIMIT = 500
        private const val MEDIA_REVIEWS_LIMIT = 100
        private const val USER_REVIEWS_LIMIT = 100
        private const val MAX_USER_REVIEWS_CACHE_SIZE = 30
    }

    override fun clearLocalCache() {
        hasLoadedInitialRatings = false
        lastRatingsRefreshMs = 0L
        userReviewsCache.clear()
        inFlightUserReviews.values.forEach { it.cancel() }
        inFlightUserReviews.clear()
    }

    override fun prefetchUserReviews(userId: String) {
        if (userId.isBlank()) return
        scope.launch {
            getUserReviews(userId)
        }
    }

    init {
        scope.launch {
            if (auth.currentUser != null) {
                refreshAllRatings()
            }
        }
    }

    override suspend fun refreshAllRatings() {
        val now = Clock.System.now().toEpochMilliseconds()
        if (hasLoadedInitialRatings && (now - lastRatingsRefreshMs) < RATINGS_REFRESH_COOLDOWN_MS) {
            return
        }

        try {
            val formattedMap = mutableMapOf<String, String>()
            val statsSnap = firestore.collection("media_stats")
                .orderBy("updatedAt", Direction.DESCENDING)
                .limit(MEDIA_STATS_INITIAL_LIMIT)
                .get()
            for (doc in statsSnap.documents) {
                runCatching {
                    val dto = doc.data<MediaStatsDto>()
                    val key = dto.mediaKey.ifBlank { doc.id }
                    if (key.isNotBlank() && dto.voteCount > 0 && dto.averageRating > 0.0) {
                        val rounded = (dto.averageRating * 10.0).roundToInt() / 10.0
                        formattedMap[key] = rounded.toString()
                    }
                }
            }

            hasLoadedInitialRatings = true
            lastRatingsRefreshMs = Clock.System.now().toEpochMilliseconds()
            _mediaRatingsFlow.value = formattedMap
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // Preserve existing ratings cache and allow retry on next trigger instead of locking out for 2 minutes.
        }
    }

    override suspend fun submitRatingOrReview(
        mediaPreview: MediaPreview,
        releaseYear: String,
        rating: Int,
        text: String?,
        containsSpoilers: Boolean?
    ): Result<Unit> {
        return try {
            val currentUser = auth.currentUser ?: throw Exception("User is not authenticated")
            val uid = currentUser.uid
            val mediaKey = mediaPreview.reviewKey
            val docId = "${mediaKey}_${uid}"
            val now = Clock.System.now().toEpochMilliseconds()
            val clampedRating = rating.coerceIn(1, 10)

            val userSnippet = fetchUserSnippetCached(uid)
            val username = userSnippet?.username ?: currentUser.displayName ?: "User"
            val avatarUrl: String? = userSnippet?.avatarUrl ?: currentUser.photoURL

            val statsRef = firestore.collection("media_stats").document(mediaKey)
            val mediaReviewRef = statsRef.collection("reviews").document(uid)
            val userReviewRef = firestore.collection("users")
                .document(uid)
                .collection("reviews")
                .document(mediaKey)

            val committedStats = firestore.runTransaction {
                val statsSnap = get(statsRef)
                val mediaReviewSnap = get(mediaReviewRef)
                val userReviewSnap = if (!mediaReviewSnap.exists) get(userReviewRef) else null

                val existingStats = if (statsSnap.exists) {
                    runCatching { statsSnap.data<MediaStatsDto>() }.getOrNull()
                } else null
                val existingDto = when {
                    mediaReviewSnap.exists -> runCatching { mediaReviewSnap.data<ReviewDto>() }.getOrNull()
                    userReviewSnap != null && userReviewSnap.exists ->
                        runCatching { userReviewSnap.data<ReviewDto>() }.getOrNull()
                    else -> null
                }

                val previousRating = existingDto?.rating?.takeIf { it in 1..10 }
                val finalText = text?.trim() ?: existingDto?.text ?: ""
                val finalSpoilers = containsSpoilers ?: existingDto?.containsSpoilers ?: false
                val finalCreatedAt = existingDto?.createdAt?.takeIf { it > 0L } ?: now
                val finalYear = releaseYear.ifBlank { existingDto?.mediaYear ?: "" }
                val existingLikedBy = existingDto?.likedBy ?: emptyList()
                val existingLikesCount = maxOf(existingDto?.likesCount ?: 0, existingLikedBy.size)

                val dto = ReviewDto(
                    id = docId,
                    mediaKey = mediaKey,
                    mediaId = mediaPreview.id,
                    mediaType = mediaPreview.mediaType.name,
                    isMovie = mediaPreview.isMovie,
                    mediaTitle = mediaPreview.title,
                    mediaYear = finalYear,
                    posterUrl = mediaPreview.posterUrl,
                    userId = uid,
                    username = username,
                    userAvatarUrl = avatarUrl,
                    rating = clampedRating,
                    text = finalText,
                    containsSpoilers = finalSpoilers,
                    likesCount = existingLikesCount,
                    likedBy = existingLikedBy,
                    createdAt = finalCreatedAt,
                    updatedAt = now
                )

                val oldCount = existingStats?.voteCount ?: 0
                val oldSum = existingStats?.ratingSum ?: 0L
                val newCount = if (previousRating == null) {
                    oldCount + 1
                } else {
                    oldCount.coerceAtLeast(1)
                }
                val rawSum = if (previousRating == null) {
                    oldSum + clampedRating
                } else {
                    (oldSum - previousRating + clampedRating).coerceAtLeast(clampedRating.toLong())
                }
                val newSum = rawSum.coerceIn(0L, newCount.toLong() * 10L)
                val newAvg = if (newCount > 0) {
                    (newSum.toDouble() / newCount.toDouble()).coerceIn(0.0, 10.0)
                } else {
                    0.0
                }

                val updatedStats = MediaStatsDto(
                    mediaKey = mediaKey,
                    mediaId = mediaPreview.id,
                    mediaType = mediaPreview.mediaType.name,
                    isMovie = mediaPreview.isMovie,
                    ratingSum = newSum,
                    voteCount = newCount,
                    averageRating = newAvg,
                    updatedAt = now
                )

                set(mediaReviewRef, dto)
                set(userReviewRef, dto)
                set(statsRef, updatedStats)
                updatedStats
            }

            updateLocalRatingBadge(mediaKey, committedStats)
            _reviewsVersion.update { it + 1L }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeUserRatingAndReview(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val mediaKey = MediaKey.reviewKey(mediaId, mediaType, isMovie)
        return removeUserRatingAndReviewByKey(
            uid = uid,
            mediaKey = mediaKey,
            mediaId = mediaId,
            mediaType = mediaType,
            isMovie = isMovie
        )
    }

    private suspend fun removeUserRatingAndReviewByKey(
        uid: String,
        mediaKey: String,
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean
    ): Result<Unit> {
        return try {
            val now = Clock.System.now().toEpochMilliseconds()
            val statsRef = firestore.collection("media_stats").document(mediaKey)
            val mediaReviewRef = statsRef.collection("reviews").document(uid)
            val userReviewRef = firestore.collection("users")
                .document(uid)
                .collection("reviews")
                .document(mediaKey)

            val updatedStats = firestore.runTransaction {
                val statsSnap = get(statsRef)
                val mediaReviewSnap = get(mediaReviewRef)
                val userReviewSnap = get(userReviewRef)

                val existingStats = if (statsSnap.exists) {
                    runCatching { statsSnap.data<MediaStatsDto>() }.getOrNull()
                } else null
                val existingDto = when {
                    mediaReviewSnap.exists -> runCatching { mediaReviewSnap.data<ReviewDto>() }.getOrNull()
                    userReviewSnap.exists -> runCatching { userReviewSnap.data<ReviewDto>() }.getOrNull()
                    else -> null
                }
                val oldRating = existingDto?.rating?.takeIf { it in 1..10 }

                if (mediaReviewSnap.exists) delete(mediaReviewRef)
                if (userReviewSnap.exists) delete(userReviewRef)

                if (oldRating != null && existingStats != null) {
                    val newCount = (existingStats.voteCount - 1).coerceAtLeast(0)
                    val newSum = (existingStats.ratingSum - oldRating).coerceIn(0L, newCount.toLong() * 10L)
                    if (newCount == 0) {
                        delete(statsRef)
                        null
                    } else {
                        val newAvg = (newSum.toDouble() / newCount.toDouble()).coerceIn(0.0, 10.0)
                        val nextStats = MediaStatsDto(
                            mediaKey = mediaKey,
                            mediaId = mediaId,
                            mediaType = mediaType.name,
                            isMovie = isMovie,
                            ratingSum = newSum,
                            voteCount = newCount,
                            averageRating = newAvg,
                            updatedAt = now
                        )
                        set(statsRef, nextStats)
                        nextStats
                    }
                } else {
                    existingStats
                }
            }

            updateLocalRatingBadge(mediaKey, updatedStats)
            _reviewsVersion.update { it + 1L }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeUserReviewTextOnly(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean
    ): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val mediaKey = MediaKey.reviewKey(mediaId, mediaType, isMovie)
            val now = Clock.System.now().toEpochMilliseconds()

            val mediaReviewRef = firestore.collection("media_stats")
                .document(mediaKey)
                .collection("reviews")
                .document(uid)
            val userReviewRef = firestore.collection("users")
                .document(uid)
                .collection("reviews")
                .document(mediaKey)

            firestore.runTransaction {
                val mediaReviewSnap = get(mediaReviewRef)
                val userReviewSnap = get(userReviewRef)
                val existingDto = when {
                    mediaReviewSnap.exists -> runCatching { mediaReviewSnap.data<ReviewDto>() }.getOrNull()
                    userReviewSnap.exists -> runCatching { userReviewSnap.data<ReviewDto>() }.getOrNull()
                    else -> null
                } ?: return@runTransaction

                val updatedDto = existingDto.copy(
                    text = "",
                    containsSpoilers = false,
                    likesCount = 0,
                    likedBy = emptyList(),
                    updatedAt = now
                )
                set(mediaReviewRef, updatedDto)
                set(userReviewRef, updatedDto)
            }

            _reviewsVersion.update { it + 1L }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteAllUserReviewsAndRatings(uid: String): Result<Unit> {
        if (uid.isBlank()) return Result.success(Unit)
        return try {
            val userReviewsSnap = firestore.collection("users")
                .document(uid)
                .collection("reviews")
                .get()

            data class DeleteTarget(
                val mediaKey: String,
                val mediaId: Int,
                val mediaType: MediaType,
                val isMovie: Boolean
            )

            val targets = userReviewsSnap.documents.mapNotNull { doc ->
                val dto = runCatching { doc.data<ReviewDto>() }.getOrNull()
                val mediaKey = dto?.mediaKey?.takeIf { it.isNotBlank() } ?: doc.id
                val mediaId = dto?.mediaId?.takeIf { it > 0 }
                    ?: runCatching { doc.get<Int>("mediaId") }.getOrNull()
                    ?: mediaKey.substringAfterLast("_").toIntOrNull()
                    ?: return@mapNotNull null
                val mediaTypeStr = dto?.mediaType?.takeIf { it.isNotBlank() }
                    ?: runCatching { doc.get<String>("mediaType") }.getOrNull()
                    ?: mediaKey.substringBefore("_")
                val mediaType = runCatching { MediaType.valueOf(mediaTypeStr) }.getOrDefault(MediaType.MOVIE)
                val isMovie = dto?.isMovie
                    ?: runCatching { doc.get<Boolean>("isMovie") }.getOrNull()
                    ?: (mediaKey.startsWith("ANIME_MOVIE_") || mediaType == MediaType.MOVIE)
                DeleteTarget(mediaKey, mediaId, mediaType, isMovie)
            }.distinctBy { it.mediaKey }

            var firstError: Throwable? = null
            targets.chunked(4).forEach { chunk ->
                val results = coroutineScope {
                    chunk.map { target ->
                        async {
                            removeUserRatingAndReviewByKey(
                                uid = uid,
                                mediaKey = target.mediaKey,
                                mediaId = target.mediaId,
                                mediaType = target.mediaType,
                                isMovie = target.isMovie
                            )
                        }
                    }.awaitAll()
                }
                results.firstOrNull { it.isFailure }?.exceptionOrNull()?.let { err ->
                    if (firstError == null) firstError = err
                }
            }

            userReviewsCache.remove(uid)
            inFlightUserReviews.remove(uid)
            _reviewsVersion.update { it + 1L }

            firstError?.let { Result.failure(it) } ?: Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun toggleReviewLike(
        mediaId: Int,
        mediaType: MediaType,
        reviewAuthorId: String,
        isMovie: Boolean
    ): Result<MediaReview> {
        return try {
            val currentUid = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            if (currentUid == reviewAuthorId) {
                throw Exception("Cannot like your own review")
            }

            val mediaKey = MediaKey.reviewKey(mediaId, mediaType, isMovie)
            val reviewDocRef = firestore.collection("media_stats")
                .document(mediaKey)
                .collection("reviews")
                .document(reviewAuthorId)
            val userReviewDocRef = firestore.collection("users")
                .document(reviewAuthorId)
                .collection("reviews")
                .document(mediaKey)

            // Never throw Kotlin exceptions inside runTransaction (crashes iOS ObjC bridge),
            // and mutate ONLY `likedBy` + `likesCount` so Firestore `isOnlyLikeMutation()` allows
            // liking legacy review documents cleanly without overwriting author fields.
            val txResult = firestore.runTransaction {
                val snap = get(reviewDocRef)
                val userSnap = get(userReviewDocRef)
                if (!snap.exists) {
                    return@runTransaction ReviewLikeTxResult.NotFound
                }
                val currentDto = runCatching { snap.data<ReviewDto>() }.getOrNull()
                    ?: return@runTransaction ReviewLikeTxResult.NotFound
                val currentLikedBy = currentDto.likedBy.toMutableSet()
                val likedAfterToggle = if (currentLikedBy.contains(currentUid)) {
                    currentLikedBy.remove(currentUid)
                    false
                } else {
                    currentLikedBy.add(currentUid)
                    true
                }
                val updatedList = currentLikedBy.toList()
                val nextDto = currentDto.copy(
                    likedBy = updatedList,
                    likesCount = updatedList.size
                )

                updateFields(reviewDocRef) {
                    "likedBy" to updatedList
                    "likesCount" to updatedList.size
                }
                if (userSnap.exists) {
                    updateFields(userReviewDocRef) {
                        "likedBy" to updatedList
                        "likesCount" to updatedList.size
                    }
                }
                ReviewLikeTxResult.Updated(nextDto, likedAfterToggle)
            }

            val (updatedDto, isLikedNow) = when (txResult) {
                is ReviewLikeTxResult.Updated -> txResult.dto to txResult.isLikedNow
                ReviewLikeTxResult.NotFound -> return Result.failure(Exception("Review not found"))
            }

            // Notification update runs best-effort outside the core like transaction.
            val notificationDocId = "like_${mediaKey}_${currentUid}"
            val notificationRef = firestore.collection("users")
                .document(reviewAuthorId)
                .collection("notifications")
                .document(notificationDocId)

            if (isLikedNow) {
                runCatching {
                    val senderSnippet = fetchUserSnippetCached(currentUid)
                    val senderName = senderSnippet?.username
                        ?: auth.currentUser?.displayName
                        ?: "User"
                    val senderAvatar = senderSnippet?.avatarUrl
                        ?: auth.currentUser?.photoURL
                    val snippet = updatedDto.text.trim().let {
                        if (it.length > 60) "${it.take(60)}..." else it
                    }
                    val notificationData = mapOf(
                        "id" to notificationDocId,
                        "type" to "REVIEW_LIKE",
                        "senderId" to currentUid,
                        "senderUsername" to senderName,
                        "senderAvatarUrl" to (senderAvatar ?: ""),
                        "targetMediaId" to mediaId,
                        "targetMediaType" to mediaType.name,
                        "targetMediaIsMovie" to isMovie,
                        "targetMediaTitle" to updatedDto.mediaTitle,
                        "reviewSnippet" to snippet,
                        "status" to "NONE",
                        "isRead" to false,
                        "createdAt" to Clock.System.now().toEpochMilliseconds()
                    )
                    notificationRef.set(notificationData)
                }
            } else {
                runCatching { notificationRef.delete() }
            }

            val authorSnippet = fetchUserSnippetCached(reviewAuthorId)
            val resultDto = updatedDto.overlayUserSnippet(authorSnippet)
            _reviewsVersion.update { it + 1L }
            Result.success(resultDto.toDomain(currentUid))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun updateLocalRatingBadge(mediaKey: String, stats: MediaStatsDto?) {
        _mediaRatingsFlow.update { currentMap ->
            val mutable = currentMap.toMutableMap()
            if (stats != null && stats.voteCount > 0 && stats.averageRating > 0.0) {
                val rounded = (stats.averageRating * 10.0).roundToInt() / 10.0
                mutable[mediaKey] = rounded.toString()
            } else {
                mutable.remove(mediaKey)
            }
            mutable
        }
    }

    private suspend fun fetchUserSnippetCached(userId: String): ResolvedUserSnippet? {
        if (userId.isBlank()) return null
        val result = userRepository.getUserProfile(userId)
        val profile = result.getOrNull()
        if (profile != null) {
            return ResolvedUserSnippet(
                exists = true,
                username = profile.username.takeIf { it.isNotBlank() },
                avatarUrl = profile.avatarUrl?.takeIf { it.isNotBlank() }
            )
        }
        return if (result.exceptionOrNull() is UserProfileNotFoundException) {
            ResolvedUserSnippet(exists = false, username = null, avatarUrl = null)
        } else {
            null
        }
    }

    private fun ReviewDto.overlayUserSnippet(snippet: ResolvedUserSnippet?): ReviewDto {
        if (snippet == null || !snippet.exists) return this
        return copy(
            username = snippet.username ?: username,
            userAvatarUrl = snippet.avatarUrl ?: userAvatarUrl
        )
    }

    override suspend fun getMediaReviewsAndRating(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean
    ): Result<Pair<OmniRatingSummary, List<MediaReview>>> {
        return try {
            val currentUid = auth.currentUser?.uid
            val mediaKey = MediaKey.reviewKey(mediaId, mediaType, isMovie)

            val statsDoc = firestore.collection("media_stats").document(mediaKey).get()
            if (!statsDoc.exists) {
                _mediaRatingsFlow.update { currentMap ->
                    if (mediaKey !in currentMap) currentMap else currentMap - mediaKey
                }
                return Result.success(OmniRatingSummary() to emptyList())
            }

            val statsDto = runCatching { statsDoc.data<MediaStatsDto>() }.getOrNull()

            val rawDtos = mutableListOf<ReviewDto>()
            val reviewsCollection = firestore.collection("media_stats")
                .document(mediaKey)
                .collection("reviews")
            val subSnap = reviewsCollection
                .orderBy("createdAt", Direction.DESCENDING)
                .limit(MEDIA_REVIEWS_LIMIT)
                .get()
            for (doc in subSnap.documents) {
                runCatching {
                    val dto = doc.data<ReviewDto>()
                    if (dto.userId.isNotBlank() && dto.rating in 1..10) {
                        rawDtos.add(dto)
                    }
                }
            }
            if (currentUid != null && rawDtos.none { it.userId == currentUid }) {
                runCatching {
                    val ownDoc = reviewsCollection.document(currentUid).get()
                    if (ownDoc.exists) {
                        val dto = ownDoc.data<ReviewDto>()
                        if (dto.userId.isNotBlank() && dto.rating in 1..10) {
                            rawDtos.add(dto)
                        }
                    }
                }
            }

            // Only resolve live user profiles for written reviews (and cached in parallel)
            val writtenUserIds = rawDtos
                .asSequence()
                .filter { it.text.isNotBlank() }
                .map { it.userId }
                .distinct()
                .toList()

            val snippetsByUser = coroutineScope {
                writtenUserIds.map { uid ->
                    async { uid to fetchUserSnippetCached(uid) }
                }.awaitAll().toMap()
            }

            val reviewsByUser = linkedMapOf<String, ReviewDto>()
            for (dto in rawDtos) {
                val snippet = snippetsByUser[dto.userId]
                if (snippet != null && !snippet.exists) continue
                reviewsByUser[dto.userId] = dto.overlayUserSnippet(snippet)
            }

            val finalVoteCount = statsDto?.voteCount ?: 0
            val finalAverage = statsDto?.averageRating ?: 0.0

            val currentUserDto = if (currentUid != null) reviewsByUser[currentUid] else null
            val currentUserDomain = currentUserDto?.toDomain(currentUid)
            val writtenReviews = reviewsByUser.values
                .filter { it.text.isNotBlank() }
                .sortedByDescending { it.createdAt }
                .map { it.toDomain(currentUid) }

            val summary = OmniRatingSummary(
                averageRating = finalAverage,
                voteCount = finalVoteCount,
                currentUserRating = currentUserDomain?.rating,
                currentUserReview = currentUserDomain
            )

            updateLocalRatingBadge(mediaKey, statsDto)

            Result.success(summary to writtenReviews)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getUserReviews(userId: String): Result<List<MediaReview>> {
        if (userId.isBlank()) return Result.success(emptyList())
        val now = Clock.System.now().toEpochMilliseconds()
        val currentVersion = _reviewsVersion.value
        userReviewsCache[userId]?.let { cached ->
            if (cached.version == currentVersion && (now - cached.cachedAtMs) < USER_REVIEWS_CACHE_TTL_MS) {
                val liveProfile = userRepository.getCachedUserProfile(userId)
                val hydrated = if (liveProfile != null) {
                    cached.reviews.map { rev ->
                        rev.copy(
                            username = liveProfile.username.ifBlank { rev.username },
                            userAvatarUrl = liveProfile.avatarUrl ?: rev.userAvatarUrl
                        )
                    }
                } else {
                    cached.reviews
                }
                return Result.success(hydrated)
            }
        }
        inFlightUserReviews[userId]?.let { existing ->
            if (existing.isActive) {
                return existing.await()
            }
        }

        val deferred = scope.async {
            try {
                val currentUid = auth.currentUser?.uid
                val reviewsMap = linkedMapOf<String, MediaReview>()

                val (userSnippet, snapshot) = coroutineScope {
                    val userDef = async { fetchUserSnippetCached(userId) }
                    val snapDef = async {
                        firestore.collection("users")
                            .document(userId)
                            .collection("reviews")
                            .orderBy("createdAt", Direction.DESCENDING)
                            .limit(USER_REVIEWS_LIMIT)
                            .get()
                    }
                    userDef.await() to snapDef.await()
                }

                for (doc in snapshot.documents) {
                    runCatching {
                        val dto = doc.data<ReviewDto>()
                        val key = dto.mediaKey.ifBlank { doc.id }
                        if (key.isNotBlank() && dto.text.isNotBlank()) {
                            reviewsMap[key] = dto
                                .overlayUserSnippet(userSnippet)
                                .toDomain(currentUid)
                        }
                    }
                }

                val sorted = reviewsMap.values.sortedByDescending { it.createdAt }
                if (userReviewsCache.size >= MAX_USER_REVIEWS_CACHE_SIZE && userId !in userReviewsCache) {
                    val oldestKey = userReviewsCache.keys.firstOrNull()
                    if (oldestKey != null) userReviewsCache.remove(oldestKey)
                }
                userReviewsCache[userId] = CachedUserReviews(
                    reviews = sorted,
                    version = _reviewsVersion.value,
                    cachedAtMs = Clock.System.now().toEpochMilliseconds()
                )
                Result.success(sorted)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                inFlightUserReviews.remove(userId)
            }
        }
        inFlightUserReviews[userId] = deferred
        return deferred.await()
    }

    private fun ReviewDto.toDomain(currentUid: String?): MediaReview {
        val parsedType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.MOVIE)
        val resolvedIsMovie = isMovie ?: (mediaKey.startsWith("ANIME_MOVIE_") || parsedType == MediaType.MOVIE)
        val effectiveLikesCount = maxOf(likesCount, likedBy.size)
        return MediaReview(
            id = id,
            mediaId = mediaId,
            mediaType = parsedType,
            mediaTitle = mediaTitle,
            mediaYear = mediaYear,
            posterUrl = posterUrl,
            userId = userId,
            username = username.ifBlank { "User" },
            userAvatarUrl = userAvatarUrl,
            rating = rating,
            text = text,
            containsSpoilers = containsSpoilers,
            likesCount = effectiveLikesCount,
            createdAt = createdAt,
            isLikedByCurrentUser = currentUid != null && likedBy.contains(currentUid),
            isOwnReview = currentUid != null && userId == currentUid,
            isMovie = resolvedIsMovie
        )
    }
}
