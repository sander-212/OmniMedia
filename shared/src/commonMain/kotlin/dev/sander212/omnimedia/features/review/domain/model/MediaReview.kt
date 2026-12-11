package dev.sander212.omnimedia.features.review.domain.model

import dev.sander212.omnimedia.core.utils.PlatformSerializable
import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlin.math.roundToInt

data class MediaReview(
    val id: String,
    val mediaId: Int,
    val mediaType: MediaType,
    val mediaTitle: String,
    val mediaYear: String,
    val posterUrl: String,
    val userId: String,
    val username: String,
    val userAvatarUrl: String?,
    val rating: Int,
    val text: String,
    val containsSpoilers: Boolean,
    val likesCount: Int,
    val createdAt: Long,
    val isLikedByCurrentUser: Boolean = false,
    val isOwnReview: Boolean = false,
    val isMovie: Boolean = (mediaType == MediaType.MOVIE)
) : PlatformSerializable {
    val reviewKey: String
        get() = MediaKey.reviewKey(mediaId, mediaType, isMovie)
}

data class OmniRatingSummary(
    val averageRating: Double = 0.0,
    val voteCount: Int = 0,
    val currentUserRating: Int? = null,
    val currentUserReview: MediaReview? = null
) {
    val formattedAverage: String
        get() = if (voteCount > 0 && averageRating > 0.0) {
            val rounded = (averageRating * 10.0).roundToInt() / 10.0
            rounded.toString()
        } else {
            "—"
        }
}
