package dev.sander212.omnimedia

import androidx.compose.ui.window.ComposeUIViewController
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler

fun MainViewController() = ComposeUIViewController { App() }

fun handleDeepLink(url: String) {
    DeepLinkHandler.handleUrl(url)
}
