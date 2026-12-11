package dev.sander212.omnimedia.core.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowScene
import platform.UIKit.popoverPresentationController

@OptIn(ExperimentalForeignApi::class)
private fun findTopViewController(): UIViewController? {
    val windowScenes = UIApplication.sharedApplication.connectedScenes
        .filterIsInstance<UIWindowScene>()
    val activeScene = windowScenes.firstOrNull {
        it.activationState == UISceneActivationStateForegroundActive
    } ?: windowScenes.firstOrNull()

    val windows = activeScene?.windows?.filterIsInstance<UIWindow>().orEmpty()
    val keyWindow = windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull()
    var topController = keyWindow?.rootViewController
    while (topController?.presentedViewController != null) {
        topController = topController.presentedViewController
    }
    return topController
}

@OptIn(ExperimentalForeignApi::class)
@Composable
actual fun rememberShareTextLauncher(): (String) -> Unit {
    return remember {
        { text: String ->
            runCatching {
                val topController = findTopViewController() ?: return@runCatching
                val controller = UIActivityViewController(
                    activityItems = listOf(text),
                    applicationActivities = null
                )
                val sourceView = topController.view
                controller.popoverPresentationController?.apply {
                    this.sourceView = sourceView
                    if (sourceView != null) {
                        val (w, h) = sourceView.bounds.useContents { size.width to size.height }
                        this.sourceRect = CGRectMake(w / 2.0, h / 2.0, 0.0, 0.0)
                    }
                    this.permittedArrowDirections = 0UL
                }
                topController.presentViewController(
                    controller,
                    animated = true,
                    completion = null
                )
            }
        }
    }
}
