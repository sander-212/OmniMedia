package dev.sander212.omnimedia.core.utils

object AndroidBuildFlags {
    @Volatile
    var isDebug: Boolean = false
}

actual val isDebugBuild: Boolean
    get() = AndroidBuildFlags.isDebug

actual val platformImageUserAgent: String =
    "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
