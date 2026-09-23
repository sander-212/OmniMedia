package dev.sander212.omnimedia.features.media.presentation.detail

import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.library.presentation.LibraryListType

data class MediaDetailState(
    val isLoading: Boolean = false,
    val mediaPreview: MediaPreview? = null,
    val detail: MediaDetail? = null,
    val error: String? = null,

    val isAddSheetVisible: Boolean = false,
    val isAddingToList: Boolean = false,
    val addSuccessMessage: String? = null,
    val addedToListType: LibraryListType? = null
)

sealed interface MediaDetailEvent {
    data class OnInit(val item: MediaPreview) : MediaDetailEvent
    data object OnBackClicked : MediaDetailEvent

    data class SetAddSheetVisibility(val isVisible: Boolean) : MediaDetailEvent
    data class OnConfirmAddToList(val listType: LibraryListType) : MediaDetailEvent
    data object ClearMessages : MediaDetailEvent

    data object OnTrailerClicked : MediaDetailEvent
    data object OnWriteReviewClicked : MediaDetailEvent

    data object OnRemoveFromList : MediaDetailEvent
}