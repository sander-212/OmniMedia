package dev.sander212.omnimedia.features.auth.presentation.welcome

import androidx.compose.runtime.Composable

data class PlatformGoogleAccount(
    val idToken: String,
    val accessToken: String? = null,
    val email: String,
    val displayName: String
)

interface PlatformGoogleSignInLauncher {
    fun launch()
}

@Composable
expect fun rememberPlatformGoogleSignInLauncher(
    serverClientId: String,
    onSuccess: (PlatformGoogleAccount) -> Unit,
    onError: (String) -> Unit,
    onCancel: () -> Unit
): PlatformGoogleSignInLauncher
