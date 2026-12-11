package dev.sander212.omnimedia.features.media.presentation.detail

import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.model.OmniRatingSummary

data class MediaDetailState(
    val isLoading: Boolean = true,
    val mediaPreview: MediaPreview? = null,
    val detail: MediaDetail? = null,
    val error: String? = null,

    val isAddSheetVisible: Boolean = false,
    val isAddingToList: Boolean = false,
    val addSuccessMessage: String? = null,
    val addedToListType: LibraryListType? = null,

    val omniRating: OmniRatingSummary = OmniRatingSummary(),
    val reviews: List<MediaReview> = emptyList(),
    val isQuickRatingSaving: Boolean = false
)

sealed interface MediaDetailEvent {
    data class OnInit(val item: MediaPreview) : MediaDetailEvent
    data object OnRetryClicked : MediaDetailEvent
    data object OnRefreshReviews : MediaDetailEvent
    data object OnBackClicked : MediaDetailEvent

    data class SetAddSheetVisibility(val isVisible: Boolean) : MediaDetailEvent
    data class OnConfirmAddToList(val listType: LibraryListType) : MediaDetailEvent
    data class OnQuickRateSelected(val rating: Int) : MediaDetailEvent
    data class OnToggleReviewLike(val review: MediaReview) : MediaDetailEvent
    data object OnDeleteOwnReview : MediaDetailEvent
    data object ClearMessages : MediaDetailEvent

    data object OnTrailerClicked : MediaDetailEvent
    data object OnRemoveFromList : MediaDetailEvent
}
