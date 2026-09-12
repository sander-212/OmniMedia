package dev.sander212.omnimedia.features.auth.presentation.login


data class EmailSignInState(
    val email: String = "",
    val password: String = "",
    val isPasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSignInSuccessful: Boolean = false
)

sealed interface EmailSignInEvent {
    data class OnEmailChanged(val email: String) : EmailSignInEvent
    data class OnPasswordChanged(val password: String) : EmailSignInEvent
    data object OnTogglePasswordVisibility : EmailSignInEvent
    data object OnSignInClicked : EmailSignInEvent
    data object OnSignUpClicked : EmailSignInEvent
    data object OnForgotPasswordClicked : EmailSignInEvent

    data object OnClearError : EmailSignInEvent
}