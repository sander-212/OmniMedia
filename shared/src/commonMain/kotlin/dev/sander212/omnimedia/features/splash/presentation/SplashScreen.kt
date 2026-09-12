package dev.sander212.omnimedia.features.splash.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.presentation.verification.EmailVerificationScreen
import dev.sander212.omnimedia.features.auth.presentation.welcome.WelcomeScreen
import dev.sander212.omnimedia.features.home.presentation.HomeScreen

class SplashScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        LaunchedEffect(Unit) {
            val user = Firebase.auth.currentUser

            if (user != null) {
                try {
                    user.reload()

                    if (user.isEmailVerified) {
                        navigator.replaceAll(HomeScreen())
                    } else {
                        navigator.replaceAll(EmailVerificationScreen())
                    }
                } catch (e: Exception) {
                    Firebase.auth.signOut()
                    navigator.replaceAll(WelcomeScreen())
                }
            } else {
                navigator.replaceAll(WelcomeScreen())
            }
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        )
    }
}