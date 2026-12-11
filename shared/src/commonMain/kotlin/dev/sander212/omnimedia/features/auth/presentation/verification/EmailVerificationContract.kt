package dev.sander212.omnimedia.features.auth.presentation.verification

data class EmailVerificationState(
    val userEmail: String = "",
    val isLoading: Boolean = false,
    val isVerified: Boolean = false,
    val isSignedOut: Boolean = false,
    val notVerifiedYet: Boolean = false,
    val resendSuccess: Boolean = false,
    val resendCooldownSeconds: Int = 0,
    val error: String? = null
)

sealed interface EmailVerificationEvent {
    data object OnCheckVerificationClicked : EmailVerificationEvent
    data object OnResendEmailClicked : EmailVerificationEvent
    data object OnSignOutClicked : EmailVerificationEvent
}
