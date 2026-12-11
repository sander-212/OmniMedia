package dev.sander212.omnimedia.features.auth.presentation.verification

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.utils.mapErrorMessage
import dev.sander212.omnimedia.features.auth.presentation.welcome.WelcomeScreen
import dev.sander212.omnimedia.features.home.presentation.HomeScreen
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

class EmailVerificationScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<EmailVerificationScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(state.isVerified) {
            if (state.isVerified) {
                navigator.replaceAll(HomeScreen())
            }
        }

        LaunchedEffect(state.isSignedOut) {
            if (state.isSignedOut) {
                navigator.replaceAll(WelcomeScreen())
            }
        }

        EmailVerificationContent(
            state = state,
            onEvent = { screenModel.onEvent(it) }
        )
    }
}

@Composable
private fun EmailVerificationContent(
    state: EmailVerificationState,
    onEvent: (EmailVerificationEvent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(48.dp))

        Icon(
            imageVector = Icons.Default.Email,
            contentDescription = null,
            modifier = Modifier.size(96.dp),
            tint = MaterialTheme.colorScheme.primary
        )

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = stringResource(Res.string.verify_email_title),
            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        if (state.userEmail.isNotBlank()) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = state.userEmail,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(Res.string.verify_email_desc),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.secondary,
            textAlign = TextAlign.Center
        )

        if (state.error != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = mapErrorMessage(state.error),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        } else if (state.notVerifiedYet) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(Res.string.verify_email_not_verified_yet),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        } else if (state.resendSuccess) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = stringResource(Res.string.verify_email_resent_success),
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.weight(1f, fill = true))
        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = { onEvent(EmailVerificationEvent.OnCheckVerificationClicked) },
            enabled = !state.isLoading,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            shape = RoundedCornerShape(50)
        ) {
            if (state.isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.5.dp
                )
            } else {
                Text(
                    text = stringResource(Res.string.verify_email_done_button),
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        TextButton(
            onClick = { onEvent(EmailVerificationEvent.OnResendEmailClicked) },
            enabled = !state.isLoading && state.resendCooldownSeconds == 0
        ) {
            val resendLabel = if (state.resendCooldownSeconds > 0) {
                stringResource(Res.string.verify_email_resend_cooldown, state.resendCooldownSeconds)
            } else {
                stringResource(Res.string.verify_email_resend_button)
            }
            Text(
                text = resendLabel,
                color = if (state.resendCooldownSeconds > 0) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.primary
                },
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(4.dp))

        TextButton(
            onClick = { onEvent(EmailVerificationEvent.OnSignOutClicked) },
            enabled = !state.isLoading
        ) {
            Text(
                text = stringResource(Res.string.verify_email_sign_out_button),
                color = MaterialTheme.colorScheme.secondary,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
