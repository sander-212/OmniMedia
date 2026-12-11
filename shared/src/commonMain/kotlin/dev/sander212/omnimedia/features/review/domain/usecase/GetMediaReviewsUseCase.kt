package dev.sander212.omnimedia.features.review.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.model.OmniRatingSummary
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository

class GetMediaReviewsUseCase(
    private val reviewRepository: ReviewRepository
) {
    suspend operator fun invoke(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean = (mediaType == MediaType.MOVIE)
    ): Result<Pair<OmniRatingSummary, List<MediaReview>>> {
        return reviewRepository.getMediaReviewsAndRating(mediaId, mediaType, isMovie)
    }
}
