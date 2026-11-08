package dev.sander212.omnimedia.features.review.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository

class RemoveUserReviewUseCase(
    private val reviewRepository: ReviewRepository
) {
    suspend operator fun invoke(mediaId: Int, mediaType: MediaType): Result<Unit> {
        return reviewRepository.removeUserRatingAndReview(mediaId, mediaType)
    }

    suspend fun deleteReviewTextOnly(mediaId: Int, mediaType: MediaType): Result<Unit> {
        return reviewRepository.removeUserReviewTextOnly(mediaId, mediaType)
    }
}
