package dev.sander212.omnimedia.core.utils

expect val isDebugBuild: Boolean

expect val platformImageUserAgent: String

inline fun debugLog(tag: String, message: () -> String) {
    if (isDebugBuild) {
        println("$tag: ${message()}")
    }
}
