package dev.sander212.omnimedia.features.auth.presentation.forgot_password

data class ForgotPasswordState(
    val email: String = "",
    val isLoading: Boolean = false,
    val isSuccess: Boolean = false,
    val error: String? = null
)

sealed interface ForgotPasswordEvent {
    data class OnEmailChanged(val email: String) : ForgotPasswordEvent
    data object OnSubmitClicked : ForgotPasswordEvent
    data object OnClearError : ForgotPasswordEvent
}