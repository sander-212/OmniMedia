package dev.sander212.omnimedia.features.home.presentation

import dev.sander212.omnimedia.features.media.domain.model.MediaItem

data class HomeState(
    val isLoading: Boolean = true,
    val movies: List<MediaItem> = emptyList(),
    val serials: List<MediaItem> = emptyList(),
    val anime: List<MediaItem> = emptyList(),
    val error: String? = null,
    val isLoggedOut: Boolean = false
)

sealed interface HomeEvent {
    data object OnSignOutClicked : HomeEvent
    data object OnRetryClicked : HomeEvent
}