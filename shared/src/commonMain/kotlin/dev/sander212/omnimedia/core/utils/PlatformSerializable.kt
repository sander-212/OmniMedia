package dev.sander212.omnimedia.core.utils

/**
 * Multiplatform marker interface mapping to [java.io.Serializable] on Android/JVM
 * so Voyager navigation screen arguments survive Android state saving cleanly
 * without coupling domain models to presentation libraries.
 */
expect interface PlatformSerializable
