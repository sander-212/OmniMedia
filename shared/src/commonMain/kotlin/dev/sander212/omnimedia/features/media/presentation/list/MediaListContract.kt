package dev.sander212.omnimedia.features.media.presentation.list

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType

data class MediaListState(
    val title: String = "",
    val items: List<MediaPreview> = emptyList(),
    val page: Int = 1,
    val isLoading: Boolean = false,
    val isLoadingMore: Boolean = false,
    val error: String? = null,
    val currentPage: Int = 1,
    val isEndOfPagination: Boolean = false
)

sealed interface MediaListEvent {
    data class OnInit(
        val type: MediaType? = null,
        val genreId: Int? = null
    ) : MediaListEvent

    data object LoadMore : MediaListEvent
    data object OnRetry : MediaListEvent
}