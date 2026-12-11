package dev.sander212.omnimedia.features.auth.presentation.welcome

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow

import dev.sander212.omnimedia.core.ui.components.OmniMediaErrorDialog
import dev.sander212.omnimedia.core.ui.utils.mapErrorMessage
import dev.sander212.omnimedia.features.auth.presentation.login.EmailSignInScreen
import dev.sander212.omnimedia.features.home.presentation.HomeScreen
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.app_name
import omnimedia.shared.generated.resources.continue_with_email
import omnimedia.shared.generated.resources.continue_with_google
import omnimedia.shared.generated.resources.error_title
import omnimedia.shared.generated.resources.ic_google
import omnimedia.shared.generated.resources.privacy_policy
import omnimedia.shared.generated.resources.terms_middle
import omnimedia.shared.generated.resources.terms_of_service
import omnimedia.shared.generated.resources.terms_prefix
import omnimedia.shared.generated.resources.terms_suffix
import omnimedia.shared.generated.resources.track_everything_discover_anything
import omnimedia.shared.generated.resources.try_again
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

class WelcomeScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<WelcomeScreenModel>()
        val state by screenModel.state.collectAsState()
        val primaryColor = MaterialTheme.colorScheme.primary
        var isGoogleLaunching by remember { mutableStateOf(false) }

        val googleSignInLauncher = rememberPlatformGoogleSignInLauncher(
            serverClientId = "739436355210-98m1aoj32ejbq9vif46ad8n0u3m4hg6l.apps.googleusercontent.com",
            onSuccess = { googleAccount ->
                isGoogleLaunching = false
                screenModel.onEvent(
                    WelcomeEvent.OnGoogleAuthResult(
                        idToken = googleAccount.idToken,
                        accessToken = googleAccount.accessToken,
                        email = googleAccount.email,
                        displayName = googleAccount.displayName
                    )
                )
            },
            onError = { errorMsg ->
                isGoogleLaunching = false
                screenModel.onEvent(WelcomeEvent.OnGoogleAuthError(errorMsg))
            },
            onCancel = {
                isGoogleLaunching = false
            }
        )

        LaunchedEffect(state.isGoogleAuthSuccessful) {
            if (state.isGoogleAuthSuccessful) {
                navigator.replaceAll(HomeScreen())
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .drawBehind {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primaryColor.copy(alpha = 0.75f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, 0f),
                            radius = size.width * 0.95f
                        )
                    )
                }
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.weight(0.8f))

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .background(
                            color = MaterialTheme.colorScheme.background,
                            shape = RoundedCornerShape(24.dp)
                        )
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(24.dp)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "OM",
                        color = MaterialTheme.colorScheme.onBackground,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 28.sp
                    )
                }

                Spacer(modifier = Modifier.height(40.dp))

                Text(
                    text = stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = stringResource(Res.string.track_everything_discover_anything),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {

                val isGoogleBusy = isGoogleLaunching || state.isLoading
                Button(
                    onClick = {
                        if (!isGoogleBusy) {
                            isGoogleLaunching = true
                            googleSignInLauncher.launch()
                        }
                    },
                    enabled = !isGoogleBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                    ),
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f))
                ) {
                    if (isGoogleBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.4.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Row(
                            modifier = Modifier.width(240.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_google),
                                contentDescription = "Google Icon",
                                modifier = Modifier.size(20.dp),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                            Text(
                                text = stringResource(Res.string.continue_with_google),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                textAlign = TextAlign.Start,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Button(
                    onClick = { navigator.push(EmailSignInScreen()) },
                    enabled = !state.isLoading && !isGoogleLaunching,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(50),
                    border = null
                ) {
                    Row(
                        modifier = Modifier.width(240.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Email,
                            contentDescription = "Email Icon",
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Text(
                            text = stringResource(Res.string.continue_with_email),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 15.sp,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                val uriHandler = LocalUriHandler.current
                val linkStyles = TextLinkStyles(
                    style = SpanStyle(
                        color = MaterialTheme.colorScheme.primary,
                        textDecoration = TextDecoration.Underline,
                        fontWeight = FontWeight.Medium
                    )
                )
                val termsUrl = "https://omnimedia-8d0bf.web.app/terms.html"
                val privacyUrl = "https://omnimedia-8d0bf.web.app/privacy.html"
                val termsText = buildAnnotatedString {
                    append(stringResource(Res.string.terms_prefix))
                    withLink(
                        LinkAnnotation.Url(
                            url = termsUrl,
                            styles = linkStyles,
                            linkInteractionListener = {
                                runCatching { uriHandler.openUri(termsUrl) }
                            }
                        )
                    ) {
                        append(stringResource(Res.string.terms_of_service))
                    }
                    append(stringResource(Res.string.terms_middle))
                    withLink(
                        LinkAnnotation.Url(
                            url = privacyUrl,
                            styles = linkStyles,
                            linkInteractionListener = {
                                runCatching { uriHandler.openUri(privacyUrl) }
                            }
                        )
                    ) {
                        append(stringResource(Res.string.privacy_policy))
                    }
                    append(stringResource(Res.string.terms_suffix))
                }

                Text(
                    text = termsText,
                    color = MaterialTheme.colorScheme.secondary,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.2.sp
                    ),
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (state.error != null) {
            OmniMediaErrorDialog(
                title = stringResource(Res.string.error_title),
                message = mapErrorMessage(rawMessage = state.error),
                buttonText = stringResource(Res.string.try_again),
                onDismiss = { screenModel.onEvent(WelcomeEvent.OnClearError) }
            )
        }
    }
}