package dev.sander212.omnimedia.features.review.domain.repository

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.model.OmniRatingSummary
import kotlinx.coroutines.flow.StateFlow

interface ReviewRepository {
    val mediaRatingsFlow: StateFlow<Map<String, String>>
    val reviewsVersion: StateFlow<Long>

    suspend fun refreshAllRatings()

    suspend fun submitRatingOrReview(
        mediaPreview: MediaPreview,
        releaseYear: String,
        rating: Int,
        text: String?,
        containsSpoilers: Boolean?
    ): Result<Unit>

    suspend fun removeUserRatingAndReview(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<Unit>

    suspend fun removeUserReviewTextOnly(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<Unit>

    suspend fun deleteAllUserReviewsAndRatings(uid: String): Result<Unit>

    suspend fun toggleReviewLike(
        mediaId: Int,
        mediaType: MediaType,
        reviewAuthorId: String,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<MediaReview>

    suspend fun getMediaReviewsAndRating(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<Pair<OmniRatingSummary, List<MediaReview>>>

    suspend fun getUserReviews(userId: String): Result<List<MediaReview>>
    fun prefetchUserReviews(userId: String)
    fun clearLocalCache()
}
