package dev.sander212.omnimedia

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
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
import coil3.annotation.ExperimentalCoilApi
import coil3.compose.setSingletonImageLoaderFactory
import coil3.network.ConnectivityChecker
import coil3.network.ktor3.KtorNetworkFetcherFactory
import coil3.request.crossfade
import com.mmk.kmpauth.google.GoogleAuthCredentials
import com.mmk.kmpauth.google.GoogleAuthProvider
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.core.deeplink.DeepLinkDestination
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler
import dev.sander212.omnimedia.core.di.appModule
import dev.sander212.omnimedia.core.network.configurePlatformImageLoader
import dev.sander212.omnimedia.core.network.createPlatformImageHttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.request.header
import io.ktor.http.HttpHeaders
import dev.sander212.omnimedia.core.ui.theme.OmniMediaTheme
import dev.sander212.omnimedia.core.ui.utils.NavigationBackGuard
import dev.sander212.omnimedia.features.auth.di.authModule
import dev.sander212.omnimedia.features.discover.di.discoverModule
import dev.sander212.omnimedia.features.friends.di.friendsModule
import dev.sander212.omnimedia.features.home.di.homeModule
import dev.sander212.omnimedia.features.home.presentation.HomeScreen
import dev.sander212.omnimedia.features.importer.di.importModule
import dev.sander212.omnimedia.features.library.di.libraryModule
import dev.sander212.omnimedia.features.media.di.mediaModule
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.party.di.partyModule
import dev.sander212.omnimedia.features.party.presentation.PartyModeScreen
import dev.sander212.omnimedia.features.profile.di.profileModule
import dev.sander212.omnimedia.features.profile.presentation.navigateToUserProfile
import dev.sander212.omnimedia.features.review.di.reviewModule
import dev.sander212.omnimedia.features.search.di.searchModule
import dev.sander212.omnimedia.features.splash.presentation.SplashScreen
import dev.sander212.omnimedia.features.user.di.userModule
import org.koin.compose.KoinApplication
import org.koin.core.logger.Level
import org.koin.dsl.koinConfiguration

private val appKoinConfiguration = koinConfiguration {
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
        friendsModule,
        discoverModule,
        partyModule,
        importModule
    )
}

private class SwipePopClockHolder {
    var lastMark: TimeMark? = null
}

@OptIn(InternalVoyagerApi::class, ExperimentalCoilApi::class)
@Composable
fun App() {

    setSingletonImageLoaderFactory { context ->
        val imageHttpClient = createPlatformImageHttpClient {
            install(HttpTimeout) {
                connectTimeoutMillis = 8_000
                socketTimeoutMillis = 15_000
                requestTimeoutMillis = 25_000
            }
            install(HttpRequestRetry) {
                retryOnException(maxRetries = 3, retryOnTimeout = true)
                retryOnServerErrors(maxRetries = 2)
                exponentialDelay(base = 1.5, baseDelayMs = 350)
            }
            defaultRequest {
                header(
                    HttpHeaders.UserAgent,
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36 OmniMedia/1.0"
                )
                header(HttpHeaders.Accept, "image/webp,image/avif,image/*,*/*;q=0.8")
            }
        }

        ImageLoader.Builder(context)
            .components {
                // Always bypass platform ConnectivityChecker so Xiaomi MIUI/HyperOS
                // ConnectivityManager quirks never falsely abort image fetches.
                add(
                    KtorNetworkFetcherFactory(
                        httpClient = { imageHttpClient },
                        connectivityChecker = { ConnectivityChecker.ONLINE }
                    )
                )
            }
            .configurePlatformImageLoader()
            .crossfade(true)
            .build()
    }

    KoinApplication(
        configuration = appKoinConfiguration,
        logLevel = Level.NONE,
        content = {
            OmniMediaTheme {

                remember {
                    GoogleAuthProvider.create(
                        credentials = GoogleAuthCredentials(serverId = "739436355210-98m1aoj32ejbq9vif46ad8n0u3m4hg6l.apps.googleusercontent.com")
                    )
                    true
                }

                val layoutDirection = LocalLayoutDirection.current
                val isRtl = layoutDirection == LayoutDirection.Rtl

                Navigator(SplashScreen()) { navigator ->
                    val swipePopClock = remember { SwipePopClockHolder() }
                    val pendingDeepLink by DeepLinkHandler.pendingDestination.collectAsState()
                    val hasHomeInStack = navigator.items.any { it is HomeScreen }

                    LaunchedEffect(pendingDeepLink, hasHomeInStack) {
                        if (!hasHomeInStack) return@LaunchedEffect
                        val dest = pendingDeepLink ?: return@LaunchedEffect
                        DeepLinkHandler.consumeDestination()
                        when (dest) {
                            is DeepLinkDestination.Media -> {
                                navigator.push(
                                    MediaDetailScreen(
                                        MediaPreview(
                                            id = dest.mediaId,
                                            title = dest.title,
                                            posterUrl = dest.posterUrl,
                                            rating = dest.rating,
                                            isMovie = dest.mediaType == MediaType.MOVIE,
                                            mediaType = dest.mediaType
                                        )
                                    )
                                )
                            }
                            is DeepLinkDestination.UserProfile -> {
                                val currentUid = Firebase.auth.currentUser?.uid
                                if (currentUid != null && dest.userId == currentUid) {
                                    navigator.popUntil { it is HomeScreen }
                                    DeepLinkHandler.requestHomeTab(4)
                                } else {
                                    navigator.navigateToUserProfile(
                                        userId = dest.userId,
                                        initialUsername = dest.username,
                                        initialAvatarUrl = null
                                    )
                                }
                            }
                            is DeepLinkDestination.PartyRoom -> {
                                if (navigator.lastItemOrNull is PartyModeScreen) {
                                    navigator.replace(PartyModeScreen(initialRoomCode = dest.roomCode))
                                } else {
                                    navigator.push(PartyModeScreen(initialRoomCode = dest.roomCode))
                                }
                            }
                        }
                    }

                    fun tryPopNavigator() {
                        val recentlySwiped =
                            swipePopClock.lastMark?.let { it.elapsedNow() < 350.milliseconds } == true
                        if (!recentlySwiped && navigator.canPop) {
                            swipePopClock.lastMark = TimeSource.Monotonic.markNow()
                            navigator.pop()
                        }
                    }

                    BackHandler(enabled = navigator.canPop) {
                        tryPopNavigator()
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(navigator.canPop, isRtl) {
                                if (!navigator.canPop) return@pointerInput
                                val edgeThresholdPx = 44.dp.toPx()
                                val popThresholdPx = 56.dp.toPx()
                                val touchSlop = viewConfiguration.touchSlop
                                awaitEachGesture {
                                    val down = awaitFirstDown(
                                        requireUnconsumed = false,
                                        pass = PointerEventPass.Initial
                                    )
                                    val isWithinStartEdge = if (isRtl) {
                                        down.position.x >= (size.width - edgeThresholdPx)
                                    } else {
                                        down.position.x <= edgeThresholdPx
                                    }
                                    if (!isWithinStartEdge || NavigationBackGuard.isEdgeSwipePopBlocked) {
                                        return@awaitEachGesture
                                    }

                                    val itemKeyAtDown = navigator.lastItemOrNull?.key
                                    val stackSizeAtDown = navigator.size
                                    var totalDx = 0f
                                    var totalDy = 0f
                                    var isBackSwipeLocked = false

                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change =
                                            event.changes.firstOrNull { it.id == down.id } ?: break
                                        val inwardDx = if (isRtl) -totalDx else totalDx
                                        if (!change.pressed) {
                                            val isSameScreen = navigator.canPop &&
                                                    navigator.size == stackSizeAtDown &&
                                                    navigator.lastItemOrNull?.key == itemKeyAtDown
                                            if (isBackSwipeLocked &&
                                                isSameScreen &&
                                                inwardDx >= popThresholdPx &&
                                                !NavigationBackGuard.isEdgeSwipePopBlocked
                                            ) {
                                                tryPopNavigator()
                                            }
                                            break
                                        }
                                        val delta = change.position - change.previousPosition
                                        totalDx += delta.x
                                        totalDy += delta.y
                                        val nextInwardDx = if (isRtl) -totalDx else totalDx

                                        if (!isBackSwipeLocked) {
                                            if (abs(totalDy) > touchSlop && abs(totalDy) > abs(totalDx)) {
                                                return@awaitEachGesture
                                            }
                                            if (nextInwardDx > touchSlop && nextInwardDx > abs(totalDy) * 1.15f) {
                                                isBackSwipeLocked = true
                                                change.consume()
                                            }
                                        } else {
                                            change.consume()
                                        }
                                    }
                                }
                            }
                    ) {
                        SlideTransition(navigator)
                    }
                }
            }
        }
    )
}
