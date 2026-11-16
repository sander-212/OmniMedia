package dev.sander212.omnimedia.core.network

import dev.sander212.omnimedia.core.utils.getPrimaryTmdbLanguage
import dev.sander212.omnimedia.shared.config.BuildKonfig
import io.ktor.client.HttpClient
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
    return HttpClient {
        install(ContentNegotiation) {
            json(Json {
                ignoreUnknownKeys = true
                isLenient = true
                explicitNulls = false
            })
        }
        install(Logging) {
            logger = Logger.SIMPLE
            level = LogLevel.ALL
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
