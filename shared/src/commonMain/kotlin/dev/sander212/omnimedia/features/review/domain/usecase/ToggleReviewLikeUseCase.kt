package dev.sander212.omnimedia.features.review.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository

class ToggleReviewLikeUseCase(
    private val reviewRepository: ReviewRepository
) {
    suspend operator fun invoke(
        mediaId: Int,
        mediaType: MediaType,
        reviewAuthorId: String,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<MediaReview> {
        return reviewRepository.toggleReviewLike(
            mediaId = mediaId,
            mediaType = mediaType,
            reviewAuthorId = reviewAuthorId,
            isMovie = isMovie
        )
    }
}
