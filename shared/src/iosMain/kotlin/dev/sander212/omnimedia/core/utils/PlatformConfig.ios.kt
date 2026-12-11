@file:OptIn(kotlin.experimental.ExperimentalNativeApi::class)

package dev.sander212.omnimedia.core.utils

import kotlin.native.Platform

actual val isDebugBuild: Boolean
    get() = Platform.isDebugBinary

actual val platformImageUserAgent: String =
    "Mozilla/5.0 (iPhone; CPU iPhone OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1"
