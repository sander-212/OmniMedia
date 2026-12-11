package dev.sander212.omnimedia.features.splash.presentation

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import dev.sander212.omnimedia.features.auth.presentation.verification.EmailVerificationScreen
import dev.sander212.omnimedia.features.auth.presentation.welcome.WelcomeScreen
import dev.sander212.omnimedia.features.home.presentation.HomeScreen
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.app_name
import omnimedia.shared.generated.resources.track_everything_discover_anything
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

class SplashScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val mediaRepository = koinInject<MediaRepository>()
        val userRepository = koinInject<UserRepository>()
        val reviewRepository = koinInject<ReviewRepository>()
        val signOutUseCase = koinInject<SignOutUseCase>()
        var startAnimation by remember { mutableStateOf(false) }

        val entryScale by animateFloatAsState(
            targetValue = if (startAnimation) 1f else 0.88f,
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
        )
        val entryAlpha by animateFloatAsState(
            targetValue = if (startAnimation) 1f else 0f,
            animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing)
        )

        val infiniteTransition = rememberInfiniteTransition()
        val barSweep by infiniteTransition.animateFloat(
            initialValue = -160f,
            targetValue = 320f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            )
        )

        LaunchedEffect(Unit) {
            startAnimation = true
            coroutineScope {
                val minSplashDelay = async { delay(700) }
                val user = Firebase.auth.currentUser
                if (user != null && user.isEmailVerified) {
                    mediaRepository.prefetchHomeAndSearch()
                    userRepository.prefetchUserProfile(user.uid)
                    reviewRepository.prefetchUserReviews(user.uid)
                }

                val destination: Screen = if (user != null) {
                    try {
                        user.reload()
                        if (user.isEmailVerified) {
                            HomeScreen()
                        } else {
                            EmailVerificationScreen()
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        if (isPermanentAuthInvalidation(e)) {
                            runCatching { signOutUseCase() }
                            WelcomeScreen()
                        } else {
                            // Offline / transient network error: keep the authenticated session intact.
                            if (user.isEmailVerified) {
                                HomeScreen()
                            } else {
                                EmailVerificationScreen()
                            }
                        }
                    }
                } else {
                    WelcomeScreen()
                }

                minSplashDelay.await()
                navigator.replaceAll(destination)
            }
        }

        val primaryColor = MaterialTheme.colorScheme.primary

        Box(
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
                },
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .padding(horizontal = 24.dp)
                    .scale(entryScale)
                    .alpha(entryAlpha),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Exact WelcomeScreen icon: adapts to light/dark theme via MaterialTheme.colorScheme
                Box(
                    modifier = Modifier
                        .size(88.dp)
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
                        fontSize = 30.sp
                    )
                }

                Spacer(modifier = Modifier.height(32.dp))

                Text(
                    text = stringResource(Res.string.app_name),
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 32.sp
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )

                Spacer(modifier = Modifier.height(10.dp))

                Text(
                    text = stringResource(Res.string.track_everything_discover_anything),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.secondary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(36.dp))

                // Subtle loading bar matching the primary blue border
                Box(
                    modifier = Modifier
                        .width(130.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(50))
                        .background(primaryColor.copy(alpha = 0.18f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        primaryColor,
                                        Color.Transparent
                                    ),
                                    start = Offset(barSweep, 0f),
                                    end = Offset(barSweep + 130f, 0f)
                                )
                            )
                    )
                }
            }
        }
    }
}

private fun isPermanentAuthInvalidation(e: Throwable): Boolean {
    val msg = buildString {
        append(e::class.simpleName.orEmpty())
        append(' ')
        append(e.message.orEmpty())
        append(' ')
        append(e.cause?.message.orEmpty())
    }.lowercase()

    return msg.contains("user-not-found") ||
        msg.contains("user_not_found") ||
        msg.contains("no user record") ||
        msg.contains("user-disabled") ||
        msg.contains("user_disabled") ||
        msg.contains("account has been disabled") ||
        msg.contains("user-token-expired") ||
        msg.contains("invalid-user-token") ||
        msg.contains("token has expired") ||
        msg.contains("credential is no longer valid")
}
