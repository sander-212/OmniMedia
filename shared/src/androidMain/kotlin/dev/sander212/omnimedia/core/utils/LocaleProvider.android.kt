package dev.sander212.omnimedia.core.utils

import java.util.Locale

actual fun getDeviceLanguage(): String {
    return Locale.getDefault().toLanguageTag()
}