package dev.sander212.omnimedia.features.review.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository

class SubmitReviewUseCase(
    private val reviewRepository: ReviewRepository
) {
    suspend operator fun invoke(
        mediaPreview: MediaPreview,
        releaseYear: String,
        rating: Int,
        text: String?,
        containsSpoilers: Boolean?
    ): Result<Unit> {
        if (rating !in 1..10) {
            return Result.failure(IllegalArgumentException("Rating must be between 1 and 10"))
        }
        return reviewRepository.submitRatingOrReview(
            mediaPreview = mediaPreview,
            releaseYear = releaseYear,
            rating = rating,
            text = text,
            containsSpoilers = containsSpoilers
        )
    }
}
