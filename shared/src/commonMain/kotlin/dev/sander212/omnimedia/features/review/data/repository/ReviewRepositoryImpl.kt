package dev.sander212.omnimedia.features.review.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.model.OmniRatingSummary
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.user.data.repository.UserProfileNotFoundException
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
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
    private val userReviewsCache = mutableMapOf<String, CachedUserReviews>()
    private val inFlightUserReviews = mutableMapOf<String, Deferred<Result<List<MediaReview>>>>()

    companion object {
        private const val RATINGS_REFRESH_COOLDOWN_MS = 120_000L
        private const val USER_REVIEWS_CACHE_TTL_MS = 180_000L
        private const val MEDIA_STATS_INITIAL_LIMIT = 500
    }

    override fun clearLocalCache() {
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
            refreshAllRatings()
        }
    }

    override suspend fun refreshAllRatings() {
        val now = Clock.System.now().toEpochMilliseconds()
        if (hasLoadedInitialRatings && (now - lastRatingsRefreshMs) < RATINGS_REFRESH_COOLDOWN_MS) {
            return
        }

        runCatching {
            val formattedMap = mutableMapOf<String, String>()

            runCatching {
                val statsSnap = firestore.collection("media_stats")
                    .limit(MEDIA_STATS_INITIAL_LIMIT)
                    .get()
                for (doc in statsSnap.documents) {
                    runCatching {
                        val dto = doc.data<MediaStatsDto>()
                        if (dto.mediaKey.isNotBlank() && dto.voteCount > 0 && dto.averageRating > 0.0) {
                            val rounded = (dto.averageRating * 10.0).roundToInt() / 10.0
                            formattedMap[dto.mediaKey] = rounded.toString()
                        }
                    }
                }
            }

            hasLoadedInitialRatings = true
            lastRatingsRefreshMs = Clock.System.now().toEpochMilliseconds()
            _mediaRatingsFlow.value = formattedMap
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
            val mediaKey = "${mediaPreview.mediaType.name}_${mediaPreview.id}"
            val docId = "${mediaKey}_${uid}"
            val now = Clock.System.now().toEpochMilliseconds()
            val clampedRating = rating.coerceIn(1, 10)

            val (userSnippet, statsAndReview) = coroutineScope {
                val userDeferred = async { fetchUserSnippetCached(uid) }
                val existingDeferred = async { readMediaStatsAndReviewDoc(mediaKey, uid) }
                userDeferred.await() to existingDeferred.await()
            }

            val username = userSnippet?.username ?: currentUser.displayName ?: "User"
            val avatarUrl: String? = userSnippet?.avatarUrl ?: currentUser.photoURL

            val (existingStats, existingDto) = statsAndReview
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

            val (mediaReviewSave, userReviewSave) = coroutineScope {
                val mediaDef = async {
                    runCatching {
                        firestore.collection("media_stats")
                            .document(mediaKey)
                            .collection("reviews")
                            .document(uid)
                            .set(dto)
                    }
                }
                val userDef = async {
                    runCatching {
                        firestore.collection("users")
                            .document(uid)
                            .collection("reviews")
                            .document(mediaKey)
                            .set(dto)
                    }
                }
                mediaDef.await() to userDef.await()
            }

            if (mediaReviewSave.isFailure && userReviewSave.isFailure) {
                throw (mediaReviewSave.exceptionOrNull() ?: userReviewSave.exceptionOrNull() ?: Exception("Failed to save review"))
            }

            updateAggregatedStatsOnUpsert(
                mediaKey = mediaKey,
                mediaId = mediaPreview.id,
                mediaType = mediaPreview.mediaType,
                existingStats = existingStats,
                previousRating = previousRating,
                newRating = clampedRating,
                now = now
            )
            _reviewsVersion.update { it + 1L }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeUserRatingAndReview(
        mediaId: Int,
        mediaType: MediaType
    ): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val mediaKey = "${mediaType.name}_${mediaId}"
            val now = Clock.System.now().toEpochMilliseconds()

            val (existingStats, existingDto) = readMediaStatsAndReviewDoc(mediaKey, uid)
            val oldRating = existingDto?.rating?.takeIf { it in 1..10 }

            coroutineScope {
                launch {
                    runCatching {
                        firestore.collection("media_stats")
                            .document(mediaKey)
                            .collection("reviews")
                            .document(uid)
                            .delete()
                    }
                }
                launch {
                    runCatching {
                        firestore.collection("users")
                            .document(uid)
                            .collection("reviews")
                            .document(mediaKey)
                            .delete()
                    }
                }
            }

            if (oldRating != null) {
                updateAggregatedStatsOnRemove(
                    mediaKey = mediaKey,
                    mediaId = mediaId,
                    mediaType = mediaType,
                    existingStats = existingStats,
                    removedRating = oldRating,
                    now = now
                )
            }
            _reviewsVersion.update { it + 1L }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeUserReviewTextOnly(
        mediaId: Int,
        mediaType: MediaType
    ): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid ?: return Result.success(Unit)
            val mediaKey = "${mediaType.name}_${mediaId}"
            val now = Clock.System.now().toEpochMilliseconds()

            val (_, existingDto) = readMediaStatsAndReviewDoc(mediaKey, uid)
            if (existingDto == null) return Result.success(Unit)

            val updatedDto = existingDto.copy(
                text = "",
                containsSpoilers = false,
                likesCount = 0,
                likedBy = emptyList(),
                updatedAt = now
            )

            coroutineScope {
                launch {
                    runCatching {
                        firestore.collection("media_stats")
                            .document(mediaKey)
                            .collection("reviews")
                            .document(uid)
                            .set(updatedDto)
                    }
                }
                launch {
                    runCatching {
                        firestore.collection("users")
                            .document(uid)
                            .collection("reviews")
                            .document(mediaKey)
                            .set(updatedDto)
                    }
                }
            }
            _reviewsVersion.update { it + 1L }

            Result.success(Unit)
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

            val targets = userReviewsSnap.documents.mapNotNull { doc ->
                val dto = runCatching { doc.data<ReviewDto>() }.getOrNull()
                val mediaId = dto?.mediaId?.takeIf { it > 0 }
                    ?: runCatching { doc.get<Int>("mediaId") }.getOrNull()
                    ?: doc.id.substringAfterLast("_").toIntOrNull()
                    ?: return@mapNotNull null
                val mediaTypeStr = dto?.mediaType?.takeIf { it.isNotBlank() }
                    ?: runCatching { doc.get<String>("mediaType") }.getOrNull()
                    ?: doc.id.substringBefore("_")
                val mediaType = runCatching { MediaType.valueOf(mediaTypeStr) }.getOrDefault(MediaType.MOVIE)
                mediaId to mediaType
            }.distinct()

            targets.chunked(4).forEach { chunk ->
                coroutineScope {
                    chunk.map { (mediaId, mediaType) ->
                        async {
                            runCatching { removeUserRatingAndReview(mediaId, mediaType) }
                        }
                    }.awaitAll()
                }
            }

            userReviewsCache.remove(uid)
            inFlightUserReviews.remove(uid)
            _reviewsVersion.update { it + 1L }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun toggleReviewLike(
        mediaId: Int,
        mediaType: MediaType,
        reviewAuthorId: String
    ): Result<MediaReview> {
        return try {
            val currentUid = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            if (currentUid == reviewAuthorId) {
                throw Exception("Cannot like your own review")
            }

            val mediaKey = "${mediaType.name}_${mediaId}"
            val reviewDocRef = firestore.collection("media_stats")
                .document(mediaKey)
                .collection("reviews")
                .document(reviewAuthorId)

            val snap = reviewDocRef.get()
            if (!snap.exists) {
                throw Exception("Review not found")
            }
            val currentDto = snap.data<ReviewDto>()

            val currentLikedBy = currentDto.likedBy.toMutableSet()
            val isLikedNow: Boolean
            if (currentLikedBy.contains(currentUid)) {
                currentLikedBy.remove(currentUid)
                isLikedNow = false
            } else {
                currentLikedBy.add(currentUid)
                isLikedNow = true
            }

            val updatedList = currentLikedBy.toList()
            val updatedDto = currentDto.copy(
                likedBy = updatedList,
                likesCount = updatedList.size
            )

            val notificationDocId = "like_${mediaKey}_${currentUid}"
            val notificationRef = firestore.collection("users")
                .document(reviewAuthorId)
                .collection("notifications")
                .document(notificationDocId)

            coroutineScope {
                launch { runCatching { reviewDocRef.set(updatedDto) } }
                launch {
                    runCatching {
                        firestore.collection("users")
                            .document(reviewAuthorId)
                            .collection("reviews")
                            .document(mediaKey)
                            .set(updatedDto)
                    }
                }
                launch {
                    if (isLikedNow) {
                        runCatching {
                            val senderSnippet = fetchUserSnippetCached(currentUid)
                            val senderName = senderSnippet?.username
                                ?: auth.currentUser?.displayName
                                ?: "User"
                            val senderAvatar = senderSnippet?.avatarUrl
                                ?: auth.currentUser?.photoURL
                            val snippet = currentDto.text.trim().let {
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
                                "targetMediaTitle" to currentDto.mediaTitle,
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
                }
            }

            val authorSnippet = fetchUserSnippetCached(reviewAuthorId)
            val resultDto = updatedDto.overlayUserSnippet(authorSnippet)
            _reviewsVersion.update { it + 1L }
            Result.success(resultDto.toDomain(currentUid))
        } catch (e: Exception) {
            Result.failure(e)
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
        mediaType: MediaType
    ): Result<Pair<OmniRatingSummary, List<MediaReview>>> {
        return try {
            val currentUid = auth.currentUser?.uid
            val mediaKey = "${mediaType.name}_${mediaId}"

            val statsDoc = runCatching {
                firestore.collection("media_stats").document(mediaKey).get()
            }.getOrNull()

            if (statsDoc == null || !statsDoc.exists) {
                _mediaRatingsFlow.update { currentMap ->
                    if (mediaKey !in currentMap) currentMap else currentMap - mediaKey
                }
                return Result.success(OmniRatingSummary() to emptyList())
            }

            val statsDto = runCatching { statsDoc.data<MediaStatsDto>() }.getOrNull()

            val rawDtos = mutableListOf<ReviewDto>()
            runCatching {
                val subSnap = firestore.collection("media_stats")
                    .document(mediaKey)
                    .collection("reviews")
                    .get()
                for (doc in subSnap.documents) {
                    runCatching {
                        val dto = doc.data<ReviewDto>()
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

            _mediaRatingsFlow.update { currentMap ->
                val mutable = currentMap.toMutableMap()
                if (finalVoteCount > 0 && finalAverage > 0.0) {
                    mutable[mediaKey] = summary.formattedAverage
                } else {
                    mutable.remove(mediaKey)
                }
                mutable
            }

            Result.success(summary to writtenReviews)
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

                runCatching {
                    val (userSnippet, snapshot) = coroutineScope {
                        val userDef = async { fetchUserSnippetCached(userId) }
                        val snapDef = async {
                            firestore.collection("users")
                                .document(userId)
                                .collection("reviews")
                                .get()
                        }
                        userDef.await() to snapDef.await()
                    }

                    for (doc in snapshot.documents) {
                        runCatching {
                            val dto = doc.data<ReviewDto>()
                            if (dto.mediaKey.isNotBlank() && dto.text.isNotBlank()) {
                                reviewsMap[dto.mediaKey] = dto
                                    .overlayUserSnippet(userSnippet)
                                    .toDomain(currentUid)
                            }
                        }
                    }
                }

                val sorted = reviewsMap.values.sortedByDescending { it.createdAt }
                userReviewsCache[userId] = CachedUserReviews(
                    reviews = sorted,
                    version = _reviewsVersion.value,
                    cachedAtMs = Clock.System.now().toEpochMilliseconds()
                )
                Result.success(sorted)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                inFlightUserReviews.remove(userId)
            }
        }
        inFlightUserReviews[userId] = deferred
        return deferred.await()
    }

    private suspend fun readMediaStatsAndReviewDoc(
        mediaKey: String,
        uid: String
    ): Pair<MediaStatsDto?, ReviewDto?> {
        return runCatching {
            val statsDoc = firestore.collection("media_stats").document(mediaKey).get()
            if (!statsDoc.exists) return null to null

            val statsDto = runCatching { statsDoc.data<MediaStatsDto>() }.getOrNull()
            val reviewDoc = firestore.collection("media_stats")
                .document(mediaKey)
                .collection("reviews")
                .document(uid)
                .get()
            val reviewDto = if (reviewDoc.exists) {
                runCatching { reviewDoc.data<ReviewDto>() }.getOrNull()
            } else null

            statsDto to reviewDto
        }.getOrDefault(null to null)
    }

    private suspend fun updateAggregatedStatsOnUpsert(
        mediaKey: String,
        mediaId: Int,
        mediaType: MediaType,
        existingStats: MediaStatsDto?,
        previousRating: Int?,
        newRating: Int,
        now: Long
    ) {
        val statsRef = firestore.collection("media_stats").document(mediaKey)

        val oldCount = existingStats?.voteCount ?: 0
        val oldSum = existingStats?.ratingSum ?: 0L

        val newCount = if (previousRating == null) {
            oldCount + 1
        } else {
            oldCount.coerceAtLeast(1)
        }

        val newSum = if (previousRating == null) {
            oldSum + newRating
        } else {
            (oldSum - previousRating + newRating).coerceAtLeast(newRating.toLong())
        }

        val newAvg = if (newCount > 0) newSum.toDouble() / newCount.toDouble() else 0.0

        val updatedStats = MediaStatsDto(
            mediaKey = mediaKey,
            mediaId = mediaId,
            mediaType = mediaType.name,
            ratingSum = newSum,
            voteCount = newCount,
            averageRating = newAvg,
            updatedAt = now
        )

        runCatching {
            statsRef.set(updatedStats)
        }

        val rounded = (newAvg * 10.0).roundToInt() / 10.0
        _mediaRatingsFlow.update { currentMap ->
            val mutable = currentMap.toMutableMap()
            mutable[mediaKey] = rounded.toString()
            mutable
        }
    }

    private suspend fun updateAggregatedStatsOnRemove(
        mediaKey: String,
        mediaId: Int,
        mediaType: MediaType,
        existingStats: MediaStatsDto?,
        removedRating: Int,
        now: Long
    ) {
        if (existingStats == null) return
        val statsRef = firestore.collection("media_stats").document(mediaKey)

        val newCount = (existingStats.voteCount - 1).coerceAtLeast(0)
        val newSum = (existingStats.ratingSum - removedRating).coerceAtLeast(0L)
        val newAvg = if (newCount > 0) newSum.toDouble() / newCount.toDouble() else 0.0

        if (newCount == 0) {
            runCatching { statsRef.delete() }
            _mediaRatingsFlow.update { currentMap ->
                val mutable = currentMap.toMutableMap()
                mutable.remove(mediaKey)
                mutable
            }
        } else {
            val updatedStats = MediaStatsDto(
                mediaKey = mediaKey,
                mediaId = mediaId,
                mediaType = mediaType.name,
                ratingSum = newSum,
                voteCount = newCount,
                averageRating = newAvg,
                updatedAt = now
            )
            runCatching { statsRef.set(updatedStats) }
            val rounded = (newAvg * 10.0).roundToInt() / 10.0
            _mediaRatingsFlow.update { currentMap ->
                val mutable = currentMap.toMutableMap()
                mutable[mediaKey] = rounded.toString()
                mutable
            }
        }
    }

    private fun ReviewDto.toDomain(currentUid: String?): MediaReview {
        val parsedType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.MOVIE)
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
            isOwnReview = currentUid != null && userId == currentUid
        )
    }
}
