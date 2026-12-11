package dev.sander212.omnimedia.features.importer.data.remote

import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.parser.ExternalListParsers
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.delay

class LetterboxdRssClient(
    private val httpClient: HttpClient
) {
    suspend fun fetchUserRss(
        rawUsername: String,
        treatFiveStarsAsFavorite: Boolean = false
    ): ParsedSourceBatch {
        val cleanUsername = rawUsername.trim()
            .removePrefix("@")
            .replace(Regex("""^https?://""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^www\.""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:letterboxd\.com|boxd\.it)/""", RegexOption.IGNORE_CASE), "")
            .substringBefore("/")
            .substringBefore("?")
            .trim()

        if (cleanUsername.isBlank()) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Empty username")
        }

        val encodedUsername = cleanUsername.encodeURLPathPart()
        suspend fun fetchFeed() = httpClient.get("https://letterboxd.com/$encodedUsername/rss/") {
            header(HttpHeaders.Accept, "application/rss+xml, application/xml, text/xml")
        }

        var response = fetchFeed()
        var retryAttempt = 0
        while (response.status == HttpStatusCode.TooManyRequests && retryAttempt < 2) {
            retryAttempt++
            val waitSeconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
                ?: (retryAttempt * 2L)
            delay(waitSeconds.coerceIn(1L, 8L) * 1_000L)
            response = fetchFeed()
        }

        if (response.status == HttpStatusCode.NotFound) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Letterboxd profile not found")
        }
        if (response.status == HttpStatusCode.TooManyRequests || response.status.value >= 500) {
            throw ImportSourceException(
                ImportErrorCode.NETWORK_ERROR,
                "Letterboxd temporarily unavailable (HTTP ${response.status.value})"
            )
        }
        if (response.status.value !in 200..299) {
            throw ImportSourceException(
                ImportErrorCode.PRIVATE_OR_UNAVAILABLE,
                "Letterboxd returned HTTP ${response.status.value}"
            )
        }

        val xml = response.bodyAsText()
        val entries = ExternalListParsers.parseLetterboxdRss(
            xmlContent = xml,
            treatFiveStarsAsFavorite = treatFiveStarsAsFavorite
        )

        if (entries.isEmpty()) {
            throw ImportSourceException(ImportErrorCode.EMPTY_LIST, "No films found in Letterboxd RSS")
        }

        return ExternalListParsers.finalizeBatch(
            source = ImportSource.LETTERBOXD,
            sourceLabel = "Letterboxd • @$cleanUsername",
            rawEntries = entries
        )
    }
}
