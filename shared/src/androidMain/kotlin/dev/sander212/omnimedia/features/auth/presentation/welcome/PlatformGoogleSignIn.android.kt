package dev.sander212.omnimedia.features.auth.presentation.welcome

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.IntentSender
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.Credential
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import com.google.android.gms.auth.api.identity.GetSignInIntentRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.CommonStatusCodes
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dev.sander212.omnimedia.core.utils.debugLog
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val HYPEROS_INSTANT_CANCEL_THRESHOLD_MS = 450L

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Suppress("DEPRECATION")
@Composable
actual fun rememberPlatformGoogleSignInLauncher(
    serverClientId: String,
    onSuccess: (PlatformGoogleAccount) -> Unit,
    onError: (String) -> Unit,
    onCancel: () -> Unit
): PlatformGoogleSignInLauncher {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val currentOnSuccess by rememberUpdatedState(onSuccess)
    val currentOnError by rememberUpdatedState(onError)
    val currentOnCancel by rememberUpdatedState(onCancel)

    var isInProgress by remember { mutableStateOf(false) }

    // Tier 3 launcher: Play Services Identity SignInClient (compatible with play-services-auth 22.0.0
    // and works reliably on Xiaomi/Poco HyperOS where Android CredentialManager fails or auto-cancels).
    val identityIntentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { activityResult ->
        isInProgress = false
        val activity = context.findActivity()
        val data = activityResult.data
        if (activity == null) {
            currentOnError("Google sign-in failed")
            return@rememberLauncherForActivityResult
        }
        if (activityResult.resultCode == Activity.RESULT_CANCELED && data == null) {
            currentOnCancel()
            return@rememberLauncherForActivityResult
        }
        try {
            val credential = Identity.getSignInClient(activity).getSignInCredentialFromIntent(data)
            val idToken = credential.googleIdToken
            if (idToken.isNullOrBlank()) {
                debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Identity sign-in returned null idToken" }
                currentOnError("Google sign-in failed")
            } else {
                currentOnSuccess(
                    PlatformGoogleAccount(
                        idToken = idToken,
                        accessToken = null,
                        email = credential.id,
                        displayName = credential.displayName?.takeIf { it.isNotBlank() } ?: "User"
                    )
                )
            }
        } catch (e: ApiException) {
            debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Identity ApiException statusCode=${e.statusCode} message=${e.message}" }
            when (e.statusCode) {
                CommonStatusCodes.CANCELED -> currentOnCancel()

                CommonStatusCodes.NETWORK_ERROR,
                CommonStatusCodes.TIMEOUT -> currentOnError("Network error during Google sign-in")

                ConnectionResult.SERVICE_MISSING,
                ConnectionResult.SERVICE_DISABLED,
                ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
                CommonStatusCodes.API_NOT_CONNECTED -> currentOnError("Google Play Services unavailable")

                else -> currentOnError("Google sign-in error (${e.statusCode})")
            }
        } catch (e: Exception) {
            debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Identity unexpected error: ${e.message}" }
            currentOnError(e.message ?: "Google sign-in failed")
        }
    }

    fun launchIdentitySignInFallback(activity: Activity) {
        try {
            val request = GetSignInIntentRequest.builder()
                .setServerClientId(serverClientId)
                .build()
            Identity.getSignInClient(activity)
                .getSignInIntent(request)
                .addOnSuccessListener { pendingIntent ->
                    try {
                        val intentSenderRequest = IntentSenderRequest.Builder(pendingIntent.intentSender).build()
                        identityIntentLauncher.launch(intentSenderRequest)
                    } catch (e: IntentSender.SendIntentException) {
                        isInProgress = false
                        debugLog("OMNIMEDIA_GOOGLE_AUTH") { "SendIntentException: ${e.message}" }
                        currentOnError("Google sign-in failed")
                    } catch (e: Exception) {
                        isInProgress = false
                        debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Identity launch exception: ${e.message}" }
                        currentOnError(e.message ?: "Google sign-in failed")
                    }
                }
                .addOnFailureListener { e ->
                    isInProgress = false
                    debugLog("OMNIMEDIA_GOOGLE_AUTH") { "getSignInIntent failed: ${e.message}" }
                    val apiEx = e as? ApiException
                    when (apiEx?.statusCode) {
                        CommonStatusCodes.NETWORK_ERROR,
                        CommonStatusCodes.TIMEOUT -> currentOnError("Network error during Google sign-in")

                        ConnectionResult.SERVICE_MISSING,
                        ConnectionResult.SERVICE_DISABLED,
                        ConnectionResult.SERVICE_VERSION_UPDATE_REQUIRED,
                        CommonStatusCodes.API_NOT_CONNECTED -> currentOnError("Google Play Services unavailable")

                        else -> currentOnError("Google sign-in failed")
                    }
                }
        } catch (e: Exception) {
            isInProgress = false
            debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Identity fallback setup error: ${e.message}" }
            currentOnError(e.message ?: "Google sign-in failed")
        }
    }

    fun parseCredentialAccount(credential: Credential): PlatformGoogleAccount? {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val parsed = GoogleIdTokenCredential.createFrom(credential.data)
            return PlatformGoogleAccount(
                idToken = parsed.idToken,
                accessToken = null,
                email = parsed.id,
                displayName = parsed.displayName?.takeIf { it.isNotBlank() } ?: "User"
            )
        }
        return null
    }

    return remember(context, serverClientId) {
        object : PlatformGoogleSignInLauncher {
            override fun launch() {
                if (isInProgress) return
                val activity = context.findActivity()
                if (activity == null) {
                    currentOnError("Google sign-in failed")
                    return
                }

                val playServicesStatus = GoogleApiAvailability.getInstance()
                    .isGooglePlayServicesAvailable(activity)
                if (playServicesStatus == ConnectionResult.SERVICE_MISSING ||
                    playServicesStatus == ConnectionResult.SERVICE_DISABLED
                ) {
                    currentOnError("Google Play Services unavailable")
                    return
                }

                isInProgress = true
                scope.launch {
                    val credentialManager = CredentialManager.create(activity)

                    // Tier 1: Official explicit Sign-In with Google button flow (not affected by One Tap cooldown)
                    val tier1Start = SystemClock.elapsedRealtime()
                    try {
                        val buttonOption = GetSignInWithGoogleOption.Builder(serverClientId).build()
                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(buttonOption)
                            .build()
                        val result = credentialManager.getCredential(
                            context = activity,
                            request = request
                        )
                        val account = parseCredentialAccount(result.credential)
                        if (account != null) {
                            isInProgress = false
                            currentOnSuccess(account)
                            return@launch
                        }
                    } catch (e: GetCredentialCancellationException) {
                        val elapsed = SystemClock.elapsedRealtime() - tier1Start
                        debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Tier1 cancelled after ${elapsed}ms: ${e.message}" }
                        if (elapsed >= HYPEROS_INSTANT_CANCEL_THRESHOLD_MS) {
                            isInProgress = false
                            currentOnCancel()
                            return@launch
                        }
                        // Instant cancellation (<450ms) happens on Xiaomi/HyperOS when CredentialManager
                        // fails/dismisses before UI appears -> fall back directly to Play Services Identity!
                        launchIdentitySignInFallback(activity)
                        return@launch
                    } catch (e: GetCredentialException) {
                        debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Tier1 failed (${e::class.simpleName}): ${e.message}" }
                        if (e is GetCredentialProviderConfigurationException ||
                            e is GetCredentialUnsupportedException
                        ) {
                            launchIdentitySignInFallback(activity)
                            return@launch
                        }
                    } catch (e: CancellationException) {
                        isInProgress = false
                        throw e
                    } catch (e: Exception) {
                        debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Tier1 unexpected (${e::class.simpleName}): ${e.message}" }
                    }

                    // Tier 2: GetGoogleIdOption without authorized-account filter
                    val tier2Start = SystemClock.elapsedRealtime()
                    try {
                        val googleIdOption = GetGoogleIdOption.Builder()
                            .setFilterByAuthorizedAccounts(false)
                            .setAutoSelectEnabled(false)
                            .setServerClientId(serverClientId)
                            .build()
                        val request = GetCredentialRequest.Builder()
                            .addCredentialOption(googleIdOption)
                            .build()
                        val result = credentialManager.getCredential(
                            context = activity,
                            request = request
                        )
                        val account = parseCredentialAccount(result.credential)
                        if (account != null) {
                            isInProgress = false
                            currentOnSuccess(account)
                            return@launch
                        }
                    } catch (e: GetCredentialCancellationException) {
                        val elapsed = SystemClock.elapsedRealtime() - tier2Start
                        debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Tier2 cancelled after ${elapsed}ms: ${e.message}" }
                        if (elapsed >= HYPEROS_INSTANT_CANCEL_THRESHOLD_MS) {
                            isInProgress = false
                            currentOnCancel()
                            return@launch
                        }
                    } catch (e: CancellationException) {
                        isInProgress = false
                        throw e
                    } catch (e: Exception) {
                        debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Tier2 failed (${e::class.simpleName}): ${e.message}" }
                    }

                    // Tier 3: Play Services Identity SignInClient (bypasses Android CredentialManager on HyperOS)
                    debugLog("OMNIMEDIA_GOOGLE_AUTH") { "Falling back to Play Services Identity SignInClient" }
                    launchIdentitySignInFallback(activity)
                }
            }
        }
    }
}
