package dev.sander212.omnimedia.core.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.popoverPresentationController

@Composable
actual fun rememberShareTextLauncher(): (String) -> Unit {
    return remember {
        { text: String ->
            runCatching {
                val controller = UIActivityViewController(
                    activityItems = listOf(text),
                    applicationActivities = null
                )
                var topController = UIApplication.sharedApplication.keyWindow?.rootViewController
                while (topController?.presentedViewController != null) {
                    topController = topController.presentedViewController
                }
                controller.popoverPresentationController?.sourceView = topController?.view
                topController?.presentViewController(
                    controller,
                    animated = true,
                    completion = null
                )
            }
        }
    }
}
