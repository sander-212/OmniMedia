package dev.sander212.omnimedia

import androidx.compose.ui.window.ComposeUIViewController
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.initialize
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler

fun MainViewController() = ComposeUIViewController {
    if (Firebase.apps().isEmpty()) {
        runCatching { Firebase.initialize() }
    }
    App()
}

fun handleDeepLink(url: String) {
    DeepLinkHandler.handleUrl(url)
}
