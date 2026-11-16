package dev.sander212.omnimedia.core.utils

import platform.Foundation.NSLocale
import platform.Foundation.countryCode
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.preferredLanguages

actual fun getDeviceLanguage(): String {
    val preferred = NSLocale.preferredLanguages
        .firstOrNull()
        ?.toString()
        ?.takeIf { it.isNotBlank() }
    if (preferred != null) {
        return preferred
    }
    val language = NSLocale.currentLocale.languageCode
    val country = NSLocale.currentLocale.countryCode ?: ""
    return if (country.isNotEmpty()) "$language-$country" else language
}