package dev.sander212.omnimedia.core.utils

expect fun getDeviceLanguage(): String

fun isUkrainianOrRussianLocale(): Boolean {
    val code = getDeviceLanguage().substringBefore("-").substringBefore("_").lowercase()
    return code == "uk" || code == "ru"
}

fun getPrimaryTmdbLanguage(): String {
    return if (isUkrainianOrRussianLocale()) "uk-UA" else "en-US"
}