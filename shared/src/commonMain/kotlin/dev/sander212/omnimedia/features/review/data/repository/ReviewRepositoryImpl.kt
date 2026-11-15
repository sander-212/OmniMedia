package dev.sander212.omnimedia.features.review.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.model.OmniRatingSummary
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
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

class ReviewRepositoryImpl : ReviewRepository {
    private val firestore = Firebase.firestore
    private val auth = Firebase.auth
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _mediaRatingsFlow = MutableStateFlow<Map<String, String>>(emptyMap())
    override val mediaRatingsFlow: StateFlow<Map<String, String>> = _mediaRatingsFlow.asStateFlow()

    init {
        scope.launch {
            refreshAllRatings()
        }
    }

    override suspend fun refreshAllRatings() {
        runCatching {
            val formattedMap = mutableMapOf<String, String>()

            runCatching {
                val statsSnap = firestore.collection("media_stats").get()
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

            var username = currentUser.displayName ?: "User"
            var avatarUrl: String? = currentUser.photoURL
            runCatching {
                val userDoc = firestore.collection("users").document(uid).get()
                if (userDoc.exists) {
                    val dbName = runCatching { userDoc.get<String>("username") }.getOrNull()
                    val dbAvatar = runCatching { userDoc.get<String>("avatarUrl") }.getOrNull()
                    if (!dbName.isNullOrBlank()) username = dbName
                    if (!dbAvatar.isNullOrBlank()) avatarUrl = dbAvatar
                }
            }

            val existingDto = readMediaReviewDoc(mediaKey, uid)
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

            val mediaReviewSave = runCatching {
                firestore.collection("media_stats")
                    .document(mediaKey)
                    .collection("reviews")
                    .document(uid)
                    .set(dto)
            }
            val userReviewSave = runCatching {
                firestore.collection("users")
                    .document(uid)
                    .collection("reviews")
                    .document(mediaKey)
                    .set(dto)
            }

            if (mediaReviewSave.isFailure && userReviewSave.isFailure) {
                throw (mediaReviewSave.exceptionOrNull() ?: userReviewSave.exceptionOrNull() ?: Exception("Failed to save review"))
            }

            updateAggregatedStatsOnUpsert(
                mediaKey = mediaKey,
                mediaId = mediaPreview.id,
                mediaType = mediaPreview.mediaType,
                previousRating = previousRating,
                newRating = clampedRating,
                now = now
            )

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
            val docId = "${mediaKey}_${uid}"
            val now = Clock.System.now().toEpochMilliseconds()

            val existingDto = readMediaReviewDoc(mediaKey, uid)
            val oldRating = existingDto?.rating?.takeIf { it in 1..10 }

            runCatching {
                firestore.collection("media_stats")
                    .document(mediaKey)
                    .collection("reviews")
                    .document(uid)
                    .delete()
            }

            runCatching {
                firestore.collection("users")
                    .document(uid)
                    .collection("reviews")
                    .document(mediaKey)
                    .delete()
            }

            runCatching {
                firestore.collection("reviews")
                    .document(docId)
                    .delete()
            }

            if (oldRating != null) {
                updateAggregatedStatsOnRemove(
                    mediaKey = mediaKey,
                    mediaId = mediaId,
                    mediaType = mediaType,
                    removedRating = oldRating,
                    now = now
                )
            }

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

            val existingDto = readMediaReviewDoc(mediaKey, uid) ?: return Result.success(Unit)

            val updatedDto = existingDto.copy(
                text = "",
                containsSpoilers = false,
                likesCount = 0,
                likedBy = emptyList(),
                updatedAt = now
            )

            runCatching {
                firestore.collection("media_stats")
                    .document(mediaKey)
                    .collection("reviews")
                    .document(uid)
                    .set(updatedDto)
            }

            runCatching {
                firestore.collection("users")
                    .document(uid)
                    .collection("reviews")
                    .document(mediaKey)
                    .set(updatedDto)
            }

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

            runCatching {
                reviewDocRef.set(updatedDto)
            }
            runCatching {
                firestore.collection("users")
                    .document(reviewAuthorId)
                    .collection("reviews")
                    .document(mediaKey)
                    .set(updatedDto)
            }

            val notificationDocId = "like_${mediaKey}_${currentUid}"
            val notificationRef = firestore.collection("users")
                .document(reviewAuthorId)
                .collection("notifications")
                .document(notificationDocId)

            if (isLikedNow) {
                runCatching {
                    var senderName = auth.currentUser?.displayName ?: "User"
                    var senderAvatar: String? = auth.currentUser?.photoURL
                    val senderDoc = firestore.collection("users").document(currentUid).get()
                    if (senderDoc.exists) {
                        val dbName = runCatching { senderDoc.get<String>("username") }.getOrNull()
                        val dbAvatar = runCatching { senderDoc.get<String>("avatarUrl") }.getOrNull()
                        if (!dbName.isNullOrBlank()) senderName = dbName
                        if (!dbAvatar.isNullOrBlank()) senderAvatar = dbAvatar
                    }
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
                runCatching {
                    notificationRef.delete()
                }
            }

            val authorDoc = fetchUserDoc(reviewAuthorId)
            val resultDto = updatedDto.overlayUserDoc(authorDoc)
            Result.success(resultDto.toDomain(currentUid))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchUserDoc(userId: String): dev.gitlive.firebase.firestore.DocumentSnapshot? {
        if (userId.isBlank()) return null
        return runCatching { firestore.collection("users").document(userId).get() }.getOrNull()
    }

    private fun ReviewDto.overlayUserDoc(
        userDoc: dev.gitlive.firebase.firestore.DocumentSnapshot?
    ): ReviewDto {
        if (userDoc == null || !userDoc.exists) return this
        val liveUsername = runCatching { userDoc.get<String>("username") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        val liveAvatar = runCatching { userDoc.get<String>("avatarUrl") }
            .getOrNull()
            ?.takeIf { it.isNotBlank() }
        return copy(
            username = liveUsername ?: username,
            userAvatarUrl = liveAvatar ?: userAvatarUrl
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
                runCatching {
                    val orphanSnap = firestore.collection("media_stats")
                        .document(mediaKey)
                        .collection("reviews")
                        .get()
                    for (doc in orphanSnap.documents) {
                        runCatching { doc.reference.delete() }
                    }
                }
                if (currentUid != null) {
                    runCatching {
                        firestore.collection("users")
                            .document(currentUid)
                            .collection("reviews")
                            .document(mediaKey)
                            .delete()
                    }
                }
                _mediaRatingsFlow.update { currentMap ->
                    val mutable = currentMap.toMutableMap()
                    mutable.remove(mediaKey)
                    mutable
                }
                return Result.success(OmniRatingSummary() to emptyList())
            }

            var statsDto = runCatching { statsDoc.data<MediaStatsDto>() }.getOrNull()

            val reviewsByUser = linkedMapOf<String, ReviewDto>()
            var orphansRemoved = false
            runCatching {
                val subSnap = firestore.collection("media_stats")
                    .document(mediaKey)
                    .collection("reviews")
                    .get()
                for (doc in subSnap.documents) {
                    runCatching {
                        val dto = doc.data<ReviewDto>()
                        if (dto.userId.isNotBlank() && dto.rating in 1..10) {
                            val userDoc = runCatching {
                                firestore.collection("users").document(dto.userId).get()
                            }.getOrNull()
                            if (userDoc != null && !userDoc.exists) {
                                runCatching { doc.reference.delete() }
                                orphansRemoved = true
                            } else {
                                reviewsByUser[dto.userId] = dto.overlayUserDoc(userDoc)
                            }
                        }
                    }
                }
            }

            if (orphansRemoved) {
                val newCount = reviewsByUser.size
                if (newCount == 0) {
                    runCatching { firestore.collection("media_stats").document(mediaKey).delete() }
                    _mediaRatingsFlow.update { currentMap ->
                        val mutable = currentMap.toMutableMap()
                        mutable.remove(mediaKey)
                        mutable
                    }
                    return Result.success(OmniRatingSummary() to emptyList())
                } else {
                    val newSum = reviewsByUser.values.sumOf { it.rating.toLong() }
                    val newAvg = newSum.toDouble() / newCount.toDouble()
                    val updatedStats = MediaStatsDto(
                        mediaKey = mediaKey,
                        mediaId = mediaId,
                        mediaType = mediaType.name,
                        ratingSum = newSum,
                        voteCount = newCount,
                        averageRating = newAvg,
                        updatedAt = Clock.System.now().toEpochMilliseconds()
                    )
                    statsDto = updatedStats
                    runCatching {
                        firestore.collection("media_stats").document(mediaKey).set(updatedStats)
                    }
                }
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
        return try {
            val currentUid = auth.currentUser?.uid
            val reviewsMap = linkedMapOf<String, MediaReview>()

            runCatching {
                val userDoc = fetchUserDoc(userId)
                val snapshot = firestore.collection("users")
                    .document(userId)
                    .collection("reviews")
                    .get()
                for (doc in snapshot.documents) {
                    runCatching {
                        val dto = doc.data<ReviewDto>()
                        if (dto.mediaKey.isNotBlank()) {
                            val mediaReviewDoc = runCatching {
                                firestore.collection("media_stats")
                                    .document(dto.mediaKey)
                                    .collection("reviews")
                                    .document(userId)
                                    .get()
                            }.getOrNull()

                            val statsDoc = runCatching {
                                firestore.collection("media_stats")
                                    .document(dto.mediaKey)
                                    .get()
                            }.getOrNull()

                            if (mediaReviewDoc != null && !mediaReviewDoc.exists || (statsDoc != null && !statsDoc.exists)) {
                                runCatching { doc.reference.delete() }
                            } else if (dto.text.isNotBlank()) {
                                val latestDto = if (mediaReviewDoc != null && mediaReviewDoc.exists) {
                                    runCatching { mediaReviewDoc.data<ReviewDto>() }.getOrDefault(dto)
                                } else dto
                                if (latestDto.text.isNotBlank()) {
                                    reviewsMap[dto.mediaKey] = latestDto
                                        .overlayUserDoc(userDoc)
                                        .toDomain(currentUid)
                                }
                            }
                        }
                    }
                }
            }

            val sorted = reviewsMap.values.sortedByDescending { it.createdAt }
            Result.success(sorted)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun readMediaReviewDoc(mediaKey: String, uid: String): ReviewDto? {
        return runCatching {
            val statsDoc = firestore.collection("media_stats").document(mediaKey).get()
            if (!statsDoc.exists) return null

            val doc = firestore.collection("media_stats")
                .document(mediaKey)
                .collection("reviews")
                .document(uid)
                .get()
            if (doc.exists) doc.data<ReviewDto>() else null
        }.getOrNull()
    }

    private suspend fun updateAggregatedStatsOnUpsert(
        mediaKey: String,
        mediaId: Int,
        mediaType: MediaType,
        previousRating: Int?,
        newRating: Int,
        now: Long
    ) {
        val statsRef = firestore.collection("media_stats").document(mediaKey)
        val existingStats = runCatching {
            val snap = statsRef.get()
            if (snap.exists) snap.data<MediaStatsDto>() else null
        }.getOrNull()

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
        removedRating: Int,
        now: Long
    ) {
        val statsRef = firestore.collection("media_stats").document(mediaKey)
        val existingStats = runCatching {
            val snap = statsRef.get()
            if (snap.exists) snap.data<MediaStatsDto>() else null
        }.getOrNull() ?: return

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
