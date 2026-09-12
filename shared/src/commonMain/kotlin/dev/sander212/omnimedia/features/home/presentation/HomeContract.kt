package dev.sander212.omnimedia.features.home.presentation

data class HomeState(
    val isLoggedOut: Boolean = false
)

sealed interface HomeEvent {
    data object OnSignOutClicked : HomeEvent
}