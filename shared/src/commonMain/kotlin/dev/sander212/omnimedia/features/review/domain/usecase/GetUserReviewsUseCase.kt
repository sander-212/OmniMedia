package dev.sander212.omnimedia.features.review.domain.usecase

import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository

class GetUserReviewsUseCase(
    private val reviewRepository: ReviewRepository
) {
    suspend operator fun invoke(userId: String): Result<List<MediaReview>> {
        return reviewRepository.getUserReviews(userId)
    }
}
