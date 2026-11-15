package dev.sander212.omnimedia

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.annotation.InternalVoyagerApi
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.internal.BackHandler
import cafe.adriel.voyager.transitions.SlideTransition
import kotlin.math.abs
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import coil3.ImageLoader
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import coil3.util.DebugLogger
import com.mmk.kmpauth.google.GoogleAuthCredentials
import com.mmk.kmpauth.google.GoogleAuthProvider
import dev.sander212.omnimedia.core.di.appModule
import dev.sander212.omnimedia.core.ui.theme.OmniMediaTheme
import dev.sander212.omnimedia.features.auth.di.authModule
import dev.sander212.omnimedia.features.friends.di.friendsModule
import dev.sander212.omnimedia.features.home.di.homeModule
import dev.sander212.omnimedia.features.library.di.libraryModule
import dev.sander212.omnimedia.features.media.di.mediaModule
import dev.sander212.omnimedia.features.profile.di.profileModule
import dev.sander212.omnimedia.features.review.di.reviewModule
import dev.sander212.omnimedia.features.search.di.searchModule
import dev.sander212.omnimedia.features.splash.presentation.SplashScreen
import dev.sander212.omnimedia.features.user.di.userModule
import io.ktor.client.HttpClient
import org.koin.compose.KoinApplication
import org.koin.core.KoinApplication
import org.koin.dsl.koinConfiguration

@OptIn(InternalVoyagerApi::class)
@Composable
fun App() {

    setSingletonImageLoaderFactory { context ->
        val imageHttpClient = HttpClient {
            install(io.ktor.client.plugins.UserAgent) {
                agent = "OmniMedia/1.0"
            }
        }

        ImageLoader.Builder(context)
            .components {
                add(KtorNetworkFetcherFactory(imageHttpClient))
            }
            .logger(DebugLogger())
            .crossfade(true)
            .build()
    }

    KoinApplication(configuration = koinConfiguration(declaration = {
        modules(
            appModule,
            authModule,
            mediaModule,
            homeModule,
            searchModule,
            libraryModule,
            profileModule,
            userModule,
            reviewModule,
            friendsModule
        )
    }), content = {
        OmniMediaTheme {

            GoogleAuthProvider.create(
                credentials = GoogleAuthCredentials(serverId = "739436355210-98m1aoj32ejbq9vif46ad8n0u3m4hg6l.apps.googleusercontent.com")
            )

            @OptIn(ExperimentalComposeUiApi::class)
            Navigator(SplashScreen()) { navigator ->
                var lastSwipePopMark by remember { mutableStateOf<TimeMark?>(null) }

                BackHandler(enabled = navigator.canPop) {
                    val recentlySwiped =
                        lastSwipePopMark?.let { it.elapsedNow() < 400.milliseconds } == true
                    if (!recentlySwiped && navigator.canPop) {
                        navigator.pop()
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(navigator.canPop) {
                            if (!navigator.canPop) return@pointerInput
                            val edgeThresholdPx = 28.dp.toPx()
                            val popThresholdPx = 72.dp.toPx()
                            awaitEachGesture {
                                val down = awaitFirstDown(
                                    requireUnconsumed = false,
                                    pass = PointerEventPass.Initial
                                )
                                if (down.position.x > edgeThresholdPx) return@awaitEachGesture

                                val itemKeyAtDown = navigator.lastItemOrNull?.key
                                val stackSizeAtDown = navigator.size
                                var totalDx = 0f
                                var totalDy = 0f

                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Final)
                                    val change =
                                        event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (!change.pressed) {
                                        val isSameScreen = navigator.canPop &&
                                                navigator.size == stackSizeAtDown &&
                                                navigator.lastItemOrNull?.key == itemKeyAtDown
                                        if (isSameScreen && totalDx > popThresholdPx && totalDx > abs(
                                                totalDy
                                            ) * 1.5f
                                        ) {
                                            lastSwipePopMark = TimeSource.Monotonic.markNow()
                                            navigator.pop()
                                        }
                                        break
                                    }
                                    if (change.isConsumed) {
                                        return@awaitEachGesture
                                    }
                                    val delta = change.position - change.previousPosition
                                    totalDx += delta.x
                                    totalDy += delta.y
                                }
                            }
                        }
                ) {
                    SlideTransition(navigator)
                }
            }
        }
    })
}
