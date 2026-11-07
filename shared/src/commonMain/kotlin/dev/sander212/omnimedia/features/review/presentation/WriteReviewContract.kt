package dev.sander212.omnimedia.features.review.presentation

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview

@Immutable
data class WriteReviewState(
    val mediaPreview: MediaPreview? = null,
    val releaseYear: String = "",
    val selectedRating: Int = 8,
    val reviewText: String = "",
    val containsSpoilers: Boolean = false,
    val isLoadingExisting: Boolean = true,
    val isSubmitting: Boolean = false,
    val isSuccess: Boolean = false,
    val error: String? = null
)

sealed interface WriteReviewEvent {
    data class OnInit(
        val mediaPreview: MediaPreview,
        val releaseYear: String,
        val initialRating: Int?,
        val initialText: String?,
        val initialSpoilers: Boolean?
    ) : WriteReviewEvent

    data class OnRatingSelected(val rating: Int) : WriteReviewEvent
    data class OnReviewTextChanged(val text: String) : WriteReviewEvent
    data class OnToggleSpoilers(val containsSpoilers: Boolean) : WriteReviewEvent
    data object OnPublishClicked : WriteReviewEvent
    data object OnClearError : WriteReviewEvent
}
