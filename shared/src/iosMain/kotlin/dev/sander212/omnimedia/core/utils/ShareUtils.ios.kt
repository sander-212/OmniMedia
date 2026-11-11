package dev.sander212.omnimedia.core.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIApplication

@Composable
actual fun rememberShareTextLauncher(): (String) -> Unit {
    return remember {
        { text: String ->
            runCatching {
                val controller = UIActivityViewController(
                    activityItems = listOf(text),
                    applicationActivities = null
                )
                UIApplication.sharedApplication.keyWindow?.rootViewController?.presentViewController(
                    controller,
                    animated = true,
                    completion = null
                )
            }
        }
    }
}
