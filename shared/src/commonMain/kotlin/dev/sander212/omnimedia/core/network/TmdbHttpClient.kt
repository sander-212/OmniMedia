package dev.sander212.omnimedia.core.network

import dev.sander212.omnimedia.core.utils.getPrimaryTmdbLanguage
import dev.sander212.omnimedia.shared.config.BuildKonfig
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.defaultRequest
import io.ktor.client.plugins.logging.LogLevel
import io.ktor.client.plugins.logging.Logger
import io.ktor.client.plugins.logging.Logging
import io.ktor.client.plugins.logging.SIMPLE
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.URLProtocol
import io.ktor.http.path
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

fun createTmdbHttpClient(): HttpClient {
    return createPlatformHttpClient {
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 20_000
            requestTimeoutMillis = 30_000
        }
        install(HttpRequestRetry) {
            retryOnException(maxRetries = 2, retryOnTimeout = true)
            retryOnServerErrors(maxRetries = 2)
            exponentialDelay(base = 1.5, baseDelayMs = 500)
        }
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
                explicitNulls = false
            })
        }
        install(Logging) {
            logger = Logger.SIMPLE
            level = LogLevel.INFO
        }
        defaultRequest {
            url {
                protocol = URLProtocol.HTTPS
                host = "api.themoviedb.org"
                path("3/")
                if (!parameters.contains("language")) {
                    parameters.append("language", getPrimaryTmdbLanguage())
                }
            }
            header(HttpHeaders.Authorization, "Bearer ${BuildKonfig.TMDB_API_KEY}")
            header(HttpHeaders.ContentType, ContentType.Application.Json)
        }
    }
}
