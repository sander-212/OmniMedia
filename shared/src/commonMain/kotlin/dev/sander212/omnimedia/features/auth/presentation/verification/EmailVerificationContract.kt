package dev.sander212.omnimedia.features.auth.presentation.verification

data class EmailVerificationState(
    val isLoading: Boolean = false,
    val isVerified: Boolean = false,
    val error: String? = null
)

sealed interface EmailVerificationEvent {
    data object OnCheckVerificationClicked : EmailVerificationEvent
    data object OnResendEmailClicked : EmailVerificationEvent
}