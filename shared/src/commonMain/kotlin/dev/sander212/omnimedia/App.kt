package dev.sander212.omnimedia

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.navigator.Navigator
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

    KoinApplication(application = {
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
    }) {
        OmniMediaTheme {

            GoogleAuthProvider.create(
                credentials = GoogleAuthCredentials(serverId = "739436355210-98m1aoj32ejbq9vif46ad8n0u3m4hg6l.apps.googleusercontent.com")
            )

            Navigator(SplashScreen())
        }
    }
}
