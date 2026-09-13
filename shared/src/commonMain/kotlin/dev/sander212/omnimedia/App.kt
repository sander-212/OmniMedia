package dev.sander212.omnimedia

import androidx.compose.runtime.Composable
import cafe.adriel.voyager.navigator.Navigator
import com.mmk.kmpauth.google.GoogleAuthCredentials
import com.mmk.kmpauth.google.GoogleAuthProvider // <--- ДОДАЙ ЦЕЙ ІМПОРТ
import dev.sander212.omnimedia.core.di.appModule
import dev.sander212.omnimedia.core.ui.theme.OmniMediaTheme
import dev.sander212.omnimedia.features.auth.di.authModule
import dev.sander212.omnimedia.features.splash.presentation.SplashScreen
import org.koin.compose.KoinApplication

@Composable
fun App() {
    KoinApplication(application = {
        modules(appModule, authModule)
    }) {
        OmniMediaTheme {

            GoogleAuthProvider.create(
                credentials = GoogleAuthCredentials(serverId = "739436355210-98m1aoj32ejbq9vif46ad8n0u3m4hg6l.apps.googleusercontent.com")
            )

            Navigator(SplashScreen())
        }
    }
}