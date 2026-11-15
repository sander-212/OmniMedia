package dev.sander212.omnimedia.features.auth.presentation.welcome

data class WelcomeState(
    val isLoading: Boolean = false,
    val isGoogleAuthSuccessful: Boolean = false,
    val error: String? = null
)

sealed interface WelcomeEvent {
    data class OnGoogleAuthResult(
        val idToken: String,
        val accessToken: String? = null,
        val email: String,
        val displayName: String
    ) : WelcomeEvent

    data class OnGoogleAuthError(val message: String) : WelcomeEvent
    data object OnClearError : WelcomeEvent
}