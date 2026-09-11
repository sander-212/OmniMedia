package dev.sander212.omnimedia

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import cafe.adriel.voyager.navigator.Navigator
import dev.sander212.omnimedia.core.di.appModule
import dev.sander212.omnimedia.core.ui.theme.OmniMediaTheme
import dev.sander212.omnimedia.features.auth.di.authModule
import dev.sander212.omnimedia.features.auth.presentation.welcome.WelcomeScreen
import org.koin.compose.KoinApplication

@Composable
fun App() {
    KoinApplication(application = {
        modules(appModule, authModule)
    }) {
        OmniMediaTheme {
            val initialScreen = remember { WelcomeScreen() }

            Navigator(initialScreen)
        }
    }
}