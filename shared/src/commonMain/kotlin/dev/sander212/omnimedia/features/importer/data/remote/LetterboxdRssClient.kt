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

class LetterboxdRssClient(
    private val httpClient: HttpClient
) {
    suspend fun fetchUserRss(
        rawUsername: String,
        treatFiveStarsAsFavorite: Boolean = false
    ): ParsedSourceBatch {
        val cleanUsername = rawUsername.trim()
            .removePrefix("@")
            .removePrefix("https://letterboxd.com/")
            .removePrefix("http://letterboxd.com/")
            .removePrefix("https://boxd.it/")
            .substringBefore("/")
            .trim()

        if (cleanUsername.isBlank()) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Empty username")
        }

        val response = httpClient.get("https://letterboxd.com/$cleanUsername/rss/") {
            header(HttpHeaders.Accept, "application/rss+xml, application/xml, text/xml")
        }

        if (response.status == HttpStatusCode.NotFound) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Letterboxd profile not found")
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
