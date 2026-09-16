package dev.sander212.omnimedia.features.media.presentation.detail

import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview

data class MediaDetailState(
    val isLoading: Boolean = false,
    val mediaPreview: MediaPreview? = null,
    val detail: MediaDetail? = null,
    val error: String? = null
)

sealed interface MediaDetailEvent {
    data class OnInit(val item: MediaPreview) : MediaDetailEvent
    data object OnBackClicked : MediaDetailEvent
    data object OnAddToListClicked : MediaDetailEvent
    data object OnTrailerClicked : MediaDetailEvent
    data object OnWriteReviewClicked : MediaDetailEvent
}