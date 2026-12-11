package dev.sander212.omnimedia.core.network

import coil3.ImageLoader
import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig

expect fun createPlatformHttpClient(block: HttpClientConfig<*>.() -> Unit = {}): HttpClient

expect fun createPlatformImageHttpClient(block: HttpClientConfig<*>.() -> Unit = {}): HttpClient

expect fun ImageLoader.Builder.configurePlatformImageLoader(): ImageLoader.Builder
