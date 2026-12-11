package dev.sander212.omnimedia.features.auth.presentation.signup

data class SignUpState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val completePassword: String = "",
    val isPasswordVisible: Boolean = false,
    val isCompletePasswordVisible: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSignUpSuccessful: Boolean = false
)

sealed interface SignUpEvent {
    data class OnUsernameChanged(val username: String) : SignUpEvent
    data class OnEmailChanged(val email: String) : SignUpEvent
    data class OnPasswordChanged(val password: String) : SignUpEvent
    data class OnCompletePasswordChanged(val password: String) : SignUpEvent
    data object OnTogglePasswordVisibility : SignUpEvent
    data object OnToggleCompletePasswordVisibility : SignUpEvent
    data object OnSignUpClicked : SignUpEvent
    data object OnSignInClicked : SignUpEvent
    data object OnNavigationHandled : SignUpEvent
    data object OnClearError : SignUpEvent
}