package dev.sander212.omnimedia.core.network

import dev.sander212.omnimedia.core.utils.getPrimaryTmdbLanguage
import dev.sander212.omnimedia.core.utils.isDebugBuild
import dev.sander212.omnimedia.shared.config.BuildKonfig
import io.ktor.client.HttpClient
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpResponseValidator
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
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLProtocol
import io.ktor.http.path
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

class TmdbApiException(
    val statusCode: Int,
    override val message: String
) : Exception(message)

fun createTmdbHttpClient(): HttpClient {
    return createPlatformHttpClient {
        expectSuccess = false
        install(HttpTimeout) {
            connectTimeoutMillis = 15_000
            socketTimeoutMillis = 20_000
            requestTimeoutMillis = 30_000
        }
        install(HttpRequestRetry) {
            retryOnException(maxRetries = 2, retryOnTimeout = true)
            retryIf(maxRetries = 2) { _, response ->
                response.status == HttpStatusCode.TooManyRequests || response.status.value in 500..599
            }
            exponentialDelay(base = 1.5, baseDelayMs = 500, respectRetryAfterHeader = true)
        }
        HttpResponseValidator {
            validateResponse { response ->
                when {
                    response.status == HttpStatusCode.Unauthorized -> {
                        throw TmdbApiException(
                            statusCode = 401,
                            message = "TMDb API authentication failed (HTTP 401). Please verify TMDB_API_KEY."
                        )
                    }
                    response.status == HttpStatusCode.TooManyRequests -> {
                        throw TmdbApiException(
                            statusCode = 429,
                            message = "TMDb API rate limit exceeded (HTTP 429). Please try again shortly."
                        )
                    }
                    response.status.value >= 500 -> {
                        throw TmdbApiException(
                            statusCode = response.status.value,
                            message = "TMDb server error (HTTP ${response.status.value})."
                        )
                    }
                }
            }
        }
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
                explicitNulls = false
            })
        }
        if (isDebugBuild) {
            install(Logging) {
                logger = Logger.SIMPLE
                level = LogLevel.INFO
            }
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
            header(HttpHeaders.Accept, ContentType.Application.Json)
        }
    }
}
