package dev.sander212.omnimedia.core.utils


import platform.Foundation.NSLocale
import platform.Foundation.currentLocale
import platform.Foundation.languageCode
import platform.Foundation.countryCode

actual fun getDeviceLanguage(): String {
    val language = NSLocale.currentLocale.languageCode
    val country = NSLocale.currentLocale.countryCode ?: ""
    return if (country.isNotEmpty()) "$language-$country" else language
}