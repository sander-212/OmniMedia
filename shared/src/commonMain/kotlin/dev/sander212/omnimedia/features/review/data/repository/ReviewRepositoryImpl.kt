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
            val currentUid = auth.currentUser?.uid
            // Map of mediaKey -> Map of userId -> rating
            val grouped = mutableMapOf<String, MutableMap<String, Int>>()

            runCatching {
                val globalSnap = firestore.collection("reviews").get()
                for (doc in globalSnap.documents) {
                    runCatching {
                        val dto = doc.data<ReviewDto>()
                        if (dto.mediaKey.isNotBlank() && dto.userId.isNotBlank() && dto.rating in 1..10) {
                            grouped.getOrPut(dto.mediaKey) { mutableMapOf() }[dto.userId] = dto.rating
                        }
                    }
                }
            }

            if (currentUid != null) {
                runCatching {
                    val userSnap = firestore.collection("users")
                        .document(currentUid)
                        .collection("reviews")
                        .get()
                    for (doc in userSnap.documents) {
                        runCatching {
                            val dto = doc.data<ReviewDto>()
                            if (dto.mediaKey.isNotBlank() && dto.rating in 1..10) {
                                grouped.getOrPut(dto.mediaKey) { mutableMapOf() }[currentUid] = dto.rating
                            }
                        }
                    }
                }
            }

            val formattedMap = grouped.mapValues { (_, userRatings) ->
                val avg = userRatings.values.average()
                val rounded = (avg * 10.0).roundToInt() / 10.0
                rounded.toString()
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

            var existingDto: ReviewDto? = null
            if (text == null || containsSpoilers == null) {
                existingDto = runCatching {
                    val userReviewDoc = firestore.collection("users")
                        .document(uid)
                        .collection("reviews")
                        .document(mediaKey)
                        .get()
                    if (userReviewDoc.exists) userReviewDoc.data<ReviewDto>() else null
                }.getOrNull() ?: runCatching {
                    val globalDoc = firestore.collection("reviews").document(docId).get()
                    if (globalDoc.exists) globalDoc.data<ReviewDto>() else null
                }.getOrNull()
            }

            val finalText = text?.trim() ?: existingDto?.text ?: ""
            val finalSpoilers = containsSpoilers ?: existingDto?.containsSpoilers ?: false
            val finalCreatedAt = existingDto?.createdAt?.takeIf { it > 0L } ?: now
            val finalYear = releaseYear.ifBlank { existingDto?.mediaYear ?: "" }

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
                rating = rating.coerceIn(1, 10),
                text = finalText,
                containsSpoilers = finalSpoilers,
                likesCount = existingDto?.likesCount ?: 0,
                createdAt = finalCreatedAt,
                updatedAt = now
            )

            val userSaveResult = runCatching {
                firestore.collection("users")
                    .document(uid)
                    .collection("reviews")
                    .document(mediaKey)
                    .set(dto)
            }

            val globalSaveResult = runCatching {
                firestore.collection("reviews")
                    .document(docId)
                    .set(dto)
            }

            if (userSaveResult.isFailure && globalSaveResult.isFailure) {
                throw (globalSaveResult.exceptionOrNull() ?: userSaveResult.exceptionOrNull() ?: Exception("Failed to save review"))
            }

            getMediaReviewsAndRating(mediaPreview.id, mediaPreview.mediaType)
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

            // Refresh rating for this media item
            getMediaReviewsAndRating(mediaId, mediaType)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMediaReviewsAndRating(
        mediaId: Int,
        mediaType: MediaType
    ): Result<Pair<OmniRatingSummary, List<MediaReview>>> {
        return try {
            val currentUid = auth.currentUser?.uid
            val mediaKey = "${mediaType.name}_${mediaId}"

            val byUserMap = linkedMapOf<String, MediaReview>()

            runCatching {
                val querySnapshot = firestore.collection("reviews")
                    .where { "mediaKey" equalTo mediaKey }
                    .get()
                for (doc in querySnapshot.documents) {
                    runCatching {
                        val dto = doc.data<ReviewDto>()
                        val domain = dto.toDomain()
                        if (domain.userId.isNotBlank() && domain.rating in 1..10) {
                            byUserMap[domain.userId] = domain
                        }
                    }
                }
            }

            if (currentUid != null && !byUserMap.containsKey(currentUid)) {
                runCatching {
                    val userDoc = firestore.collection("users")
                        .document(currentUid)
                        .collection("reviews")
                        .document(mediaKey)
                        .get()
                    if (userDoc.exists) {
                        val dto = userDoc.data<ReviewDto>()
                        val domain = dto.toDomain()
                        if (domain.rating in 1..10) {
                            byUserMap[currentUid] = domain
                        }
                    }
                }
            }

            val allEntries = byUserMap.values.toList()
            val voteCount = allEntries.size
            val averageRating = if (voteCount > 0) {
                allEntries.sumOf { it.rating }.toDouble() / voteCount.toDouble()
            } else {
                0.0
            }

            val currentUserEntry = currentUid?.let { byUserMap[it] }
            val writtenReviews = allEntries
                .filter { it.text.isNotBlank() }
                .sortedByDescending { it.createdAt }

            val summary = OmniRatingSummary(
                averageRating = averageRating,
                voteCount = voteCount,
                currentUserRating = currentUserEntry?.rating,
                currentUserReview = currentUserEntry
            )

            _mediaRatingsFlow.update { currentMap ->
                val mutable = currentMap.toMutableMap()
                if (voteCount > 0) {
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
            val reviewsMap = linkedMapOf<String, MediaReview>()

            runCatching {
                val snapshot = firestore.collection("users")
                    .document(userId)
                    .collection("reviews")
                    .get()
                for (doc in snapshot.documents) {
                    runCatching {
                        val dto = doc.data<ReviewDto>()
                        if (dto.text.isNotBlank()) {
                            reviewsMap[dto.mediaKey] = dto.toDomain()
                        }
                    }
                }
            }

            if (reviewsMap.isEmpty()) {
                runCatching {
                    val snapshot = firestore.collection("reviews")
                        .where { "userId" equalTo userId }
                        .get()
                    for (doc in snapshot.documents) {
                        runCatching {
                            val dto = doc.data<ReviewDto>()
                            if (dto.text.isNotBlank()) {
                                reviewsMap[dto.mediaKey] = dto.toDomain()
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

    private fun ReviewDto.toDomain(): MediaReview {
        val parsedType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.MOVIE)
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
            likesCount = likesCount,
            createdAt = createdAt
        )
    }
}
