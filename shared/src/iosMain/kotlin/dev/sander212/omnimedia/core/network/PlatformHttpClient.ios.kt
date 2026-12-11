package dev.sander212.omnimedia.core.network

import coil3.ImageLoader
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.darwin.Darwin

actual fun createPlatformHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient {
    return HttpClient(Darwin) {
        block()
    }
}

actual fun createPlatformImageHttpClient(block: HttpClientConfig<*>.() -> Unit): HttpClient {
    return HttpClient(Darwin) {
        block()
    }
}

actual fun ImageLoader.Builder.configurePlatformImageLoader(): ImageLoader.Builder = this
