package dev.sander212.omnimedia

import androidx.compose.ui.window.ComposeUIViewController
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.apps
import dev.gitlive.firebase.initialize
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler

private var isFirebaseInitialized = false

fun initializeFirebaseIfNeeded() {
    if (isFirebaseInitialized) return
    if (Firebase.apps().isEmpty()) {
        Firebase.initialize()
    }
    isFirebaseInitialized = true
}

fun MainViewController() = run {
    initializeFirebaseIfNeeded()
    ComposeUIViewController {
        App()
    }
}

fun handleDeepLink(url: String) {
    DeepLinkHandler.handleUrl(url)
}
