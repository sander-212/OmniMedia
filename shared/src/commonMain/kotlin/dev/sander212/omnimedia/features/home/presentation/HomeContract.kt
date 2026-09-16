package dev.sander212.omnimedia.features.home.presentation

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview

data class HomeState(
    val isLoading: Boolean = true,
    val movies: List<MediaPreview> = emptyList(),
    val serials: List<MediaPreview> = emptyList(),
    val anime: List<MediaPreview> = emptyList(),
    val error: String? = null,
    val isLoggedOut: Boolean = false
)

sealed interface HomeEvent {
    data object OnSignOutClicked : HomeEvent
    data object OnRetryClicked : HomeEvent
}