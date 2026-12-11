package dev.sander212.omnimedia.features.review.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository

class RemoveUserReviewUseCase(
    private val reviewRepository: ReviewRepository
) {
    suspend operator fun invoke(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<Unit> {
        return reviewRepository.removeUserRatingAndReview(mediaId, mediaType, isMovie)
    }

    suspend fun deleteReviewTextOnly(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<Unit> {
        return reviewRepository.removeUserReviewTextOnly(mediaId, mediaType, isMovie)
    }
}
