package dev.sander212.omnimedia.features.importer.data.remote

import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.parser.ExternalListParsers
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.delay
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull

class MalListApiClient(
    private val httpClient: HttpClient
) {
    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    suspend fun fetchUserAnimeList(rawUsername: String): ParsedSourceBatch {
        val cleanUsername = rawUsername.trim()
            .removePrefix("@")
            .replace(Regex("""^https?://""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^www\.""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^myanimelist\.net/(?:animelist|profile)/""", RegexOption.IGNORE_CASE), "")
            .substringBefore("/")
            .substringBefore("?")
            .trim()

        if (cleanUsername.isBlank()) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Empty username")
        }

        val encodedUsername = cleanUsername.encodeURLPathPart()
        val entries = mutableListOf<ParsedImportEntry>()
        var offset = 0
        val pageSize = 300
        val maxPages = 30

        for (page in 0 until maxPages) {
            suspend fun fetchPage() = httpClient.get("https://myanimelist.net/animelist/$encodedUsername/load.json") {
                parameter("status", "7")
                parameter("offset", offset.toString())
                header(HttpHeaders.Accept, "application/json")
            }

            var response = fetchPage()
            var retryAttempt = 0
            while (response.status == HttpStatusCode.TooManyRequests && retryAttempt < 2) {
                retryAttempt++
                val waitSeconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
                    ?: (retryAttempt * 2L)
                delay(waitSeconds.coerceIn(1L, 8L) * 1_000L)
                response = fetchPage()
            }

            if (page == 0) {
                if (response.status == HttpStatusCode.NotFound) {
                    throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "MyAnimeList user not found")
                }
                if (response.status == HttpStatusCode.Forbidden || response.status == HttpStatusCode.BadRequest) {
                    throw ImportSourceException(ImportErrorCode.PRIVATE_OR_UNAVAILABLE, "MyAnimeList list is private")
                }
                if (response.status == HttpStatusCode.TooManyRequests || response.status.value >= 500) {
                    throw ImportSourceException(
                        ImportErrorCode.NETWORK_ERROR,
                        "MyAnimeList temporarily unavailable (HTTP ${response.status.value})"
                    )
                }
                if (response.status.value !in 200..299) {
                    throw ImportSourceException(
                        ImportErrorCode.PRIVATE_OR_UNAVAILABLE,
                        "MyAnimeList returned HTTP ${response.status.value}"
                    )
                }
            } else if (response.status.value !in 200..299) {
                throw ImportSourceException(
                    ImportErrorCode.NETWORK_ERROR,
                    "MyAnimeList failed on page ${page + 1} (HTTP ${response.status.value})"
                )
            }

            val rawBody = response.bodyAsText()
            val parsedArray = runCatching { json.parseToJsonElement(rawBody) as? JsonArray }.getOrNull()
            if (parsedArray == null) {
                if (page == 0) {
                    throw ImportSourceException(ImportErrorCode.PRIVATE_OR_UNAVAILABLE, "MAL list is private or unavailable")
                } else {
                    throw ImportSourceException(
                        ImportErrorCode.NETWORK_ERROR,
                        "MyAnimeList returned an invalid response on page ${page + 1}"
                    )
                }
            }

            if (parsedArray.isEmpty()) break

            parsedArray.forEachIndexed { idx, element ->
                val obj = element as? JsonObject ?: return@forEachIndexed
                val titleEng = obj.str("anime_title_eng")
                val titleDefault = obj.str("anime_title")
                val primaryTitle = titleEng ?: titleDefault ?: return@forEachIndexed
                val altTitles = buildList {
                    if (titleDefault != null && !titleDefault.equals(primaryTitle, ignoreCase = true)) {
                        add(titleDefault)
                    }
                }

                val statusCode = obj.intVal("status") ?: 2
                val targetList = when (statusCode) {
                    2 -> LibraryListType.WATCHED
                    1, 3, 6 -> LibraryListType.PLAN_TO_WATCH
                    4 -> LibraryListType.DROPPED
                    else -> LibraryListType.WATCHED
                }

                val score = obj.intVal("score")?.takeIf { it in 1..10 }
                val mediaTypeStr = obj.str("anime_media_type_string").orEmpty()
                val mediaHint = if (mediaTypeStr.equals("Movie", ignoreCase = true)) {
                    ImportMediaTypeHint.ANIME_MOVIE
                } else {
                    ImportMediaTypeHint.ANIME_SERIES
                }

                val startDateStr = obj.str("anime_start_date_string").orEmpty()
                val year = Regex("""(?:19|20)\d{2}""").find(startDateStr)?.value?.toIntOrNull()
                val malId = obj.intVal("anime_id")

                entries.add(
                    ParsedImportEntry(
                        sourceKey = "mal_${malId ?: (offset + idx)}",
                        title = primaryTitle,
                        alternativeTitles = altTitles,
                        year = year,
                        mediaTypeHint = mediaHint,
                        targetList = targetList,
                        userRating = score
                    )
                )
            }

            if (parsedArray.size < pageSize) break
            offset += pageSize
            delay(200L)
        }

        if (entries.isEmpty()) {
            throw ImportSourceException(ImportErrorCode.EMPTY_LIST, "No anime entries found")
        }

        return ExternalListParsers.finalizeBatch(
            source = ImportSource.MYANIMELIST,
            sourceLabel = "MyAnimeList • @$cleanUsername",
            rawEntries = entries
        )
    }

    private fun JsonObject.str(key: String): String? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return prim.contentOrNull?.trim()?.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JsonObject.intVal(key: String): Int? {
        val prim = this[key] as? JsonPrimitive ?: return null
        return prim.intOrNull ?: prim.contentOrNull?.toIntOrNull()
    }
}
