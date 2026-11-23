package dev.sander212.omnimedia.features.auth.presentation.welcome

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import com.mmk.kmpauth.core.auth.KMPAuthUserCancelledException
import com.mmk.kmpauth.google.rememberGoogleSignInState

@Composable
actual fun rememberPlatformGoogleSignInLauncher(
    serverClientId: String,
    onSuccess: (PlatformGoogleAccount) -> Unit,
    onError: (String) -> Unit,
    onCancel: () -> Unit
): PlatformGoogleSignInLauncher {
    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnCancel by rememberUpdatedState(onCancel)

    val signInState = rememberGoogleSignInState(
        filterByAuthorizedAccounts = false,
        isAutoSelectEnabled = false,
        onResult = { result ->
            result.fold(
                onSuccess = { user ->
                    val token = user.idToken.orEmpty()
                    if (token.isBlank()) {
                        currentOnError("Google sign-in failed")
                    } else {
                        currentOnSuccess(
                            PlatformGoogleAccount(
                                idToken = token,
                                accessToken = user.accessToken,
                                email = user.email.orEmpty(),
                                displayName = user.displayName?.takeIf { it.isNotBlank() } ?: "User"
                            )
                        )
                    }
                },
                onFailure = { error ->
                    if (error is KMPAuthUserCancelledException) {
                        currentOnCancel()
                    } else {
                        currentOnError(error.message ?: "Google sign-in failed")
                    }
                }
            )
        }
    )

    return remember(signInState) {
        object : PlatformGoogleSignInLauncher {
            override fun launch() {
                signInState.launch()
            }
        }
    }
}
