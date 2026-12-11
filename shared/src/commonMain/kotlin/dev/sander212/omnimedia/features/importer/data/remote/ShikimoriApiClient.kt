package dev.sander212.omnimedia.features.importer.data.remote

import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.parser.ExternalListParsers
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodeURLPathPart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
private data class ShikimoriUserDto(
    val id: Int,
    val nickname: String? = null
)

@Serializable
private data class ShikimoriFavouritesDto(
    val animes: List<ShikimoriFavItemDto> = emptyList()
)

@Serializable
private data class ShikimoriFavItemDto(
    val id: Int
)

@Serializable
private data class ShikimoriAnimeRateDto(
    val id: Int = 0,
    val score: Int = 0,
    val status: String = "",
    val anime: ShikimoriAnimeDto? = null
)

@Serializable
private data class ShikimoriAnimeDto(
    val id: Int,
    val name: String? = null,
    val russian: String? = null,
    val kind: String? = null,
    @SerialName("aired_on") val airedOn: String? = null
)

class ShikimoriApiClient(
    private val httpClient: HttpClient
) {
    companion object {
        private val HOSTS = listOf("https://shikimori.one", "https://shikimori.io")
        private const val PAGE_LIMIT = 500
        private const val MAX_PAGES = 30
    }

    suspend fun fetchUserAnimeList(rawUsername: String): ParsedSourceBatch {
        val cleanUsername = rawUsername.trim()
            .removePrefix("@")
            .replace(Regex("""^https?://""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^www\.""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:shikimori\.one|shikimori\.io|shiki\.one)/""", RegexOption.IGNORE_CASE), "")
            .substringBefore("/")
            .substringBefore("?")
            .trim()

        if (cleanUsername.isBlank()) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Empty username")
        }

        val (activeHost, user) = resolveUserAcrossHosts(cleanUsername)

        // Best-effort fetch of user's favourite anime IDs (with 429 retry).
        val favouriteIds = try {
            val favResponse = requestWithRetry("$activeHost/api/users/${user.id}/favourites") {
                header(HttpHeaders.Accept, "application/json")
            }
            if (favResponse.status.value in 200..299) {
                favResponse.body<ShikimoriFavouritesDto>().animes.map { it.id }.toSet()
            } else {
                emptySet()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            emptySet()
        }

        val entries = mutableListOf<ParsedImportEntry>()

        for (page in 1..MAX_PAGES) {
            val response = requestWithRetry("$activeHost/api/users/${user.id}/anime_rates") {
                parameter("limit", PAGE_LIMIT.toString())
                parameter("page", page.toString())
                header(HttpHeaders.Accept, "application/json")
            }

            if (page == 1) {
                if (response.status == HttpStatusCode.Forbidden) {
                    throw ImportSourceException(ImportErrorCode.PRIVATE_OR_UNAVAILABLE, "Shikimori list is private")
                }
                if (response.status == HttpStatusCode.TooManyRequests || response.status.value >= 500) {
                    throw ImportSourceException(
                        ImportErrorCode.NETWORK_ERROR,
                        "Shikimori temporarily unavailable (HTTP ${response.status.value})"
                    )
                }
                if (response.status.value !in 200..299) {
                    throw ImportSourceException(
                        ImportErrorCode.PRIVATE_OR_UNAVAILABLE,
                        "Shikimori returned HTTP ${response.status.value}"
                    )
                }
            } else if (response.status.value !in 200..299) {
                throw ImportSourceException(
                    ImportErrorCode.NETWORK_ERROR,
                    "Shikimori failed on page $page (HTTP ${response.status.value})"
                )
            }

            val pageItems = try {
                response.body<List<ShikimoriAnimeRateDto>>()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (page == 1) {
                    throw ImportSourceException(ImportErrorCode.PRIVATE_OR_UNAVAILABLE, e.message ?: "Invalid Shikimori response")
                } else {
                    throw ImportSourceException(ImportErrorCode.NETWORK_ERROR, "Shikimori returned invalid data on page $page")
                }
            }
            if (pageItems.isEmpty()) break

            pageItems.forEach { rate ->
                val anime = rate.anime ?: return@forEach
                val latinName = anime.name?.trim()?.takeIf { it.isNotBlank() }
                val russianName = anime.russian?.trim()?.takeIf { it.isNotBlank() }
                val primaryTitle = latinName ?: russianName ?: return@forEach
                val altTitles = buildList {
                    if (russianName != null && !russianName.equals(primaryTitle, ignoreCase = true)) {
                        add(russianName)
                    }
                }

                val targetList = if (anime.id in favouriteIds) {
                    LibraryListType.FAVORITES
                } else {
                    ExternalListParsers.mapExternalStatus(rate.status, LibraryListType.WATCHED)
                }

                val mediaHint = if (anime.kind.equals("movie", ignoreCase = true)) {
                    ImportMediaTypeHint.ANIME_MOVIE
                } else {
                    ImportMediaTypeHint.ANIME_SERIES
                }

                val year = anime.airedOn?.substringBefore("-")?.toIntOrNull()?.takeIf { it in 1900..2100 }
                val rating = rate.score.takeIf { it in 1..10 }

                entries.add(
                    ParsedImportEntry(
                        sourceKey = "shiki_${anime.id}",
                        title = primaryTitle,
                        alternativeTitles = altTitles,
                        year = year,
                        mediaTypeHint = mediaHint,
                        targetList = targetList,
                        userRating = rating,
                        isLiked = anime.id in favouriteIds
                    )
                )
            }

            if (pageItems.size < PAGE_LIMIT) break
            // Respect Shikimori's 5 requests/sec rate limit cleanly.
            delay(250L)
        }

        if (entries.isEmpty()) {
            throw ImportSourceException(ImportErrorCode.EMPTY_LIST, "No anime entries found on Shikimori")
        }

        return ExternalListParsers.finalizeBatch(
            source = ImportSource.SHIKIMORI,
            sourceLabel = "Shikimori • ${user.nickname ?: cleanUsername}",
            rawEntries = entries
        )
    }

    private suspend fun resolveUserAcrossHosts(username: String): Pair<String, ShikimoriUserDto> {
        val encoded = username.encodeURLPathPart()
        var lastException: Exception? = null

        for (host in HOSTS) {
            try {
                val response = requestWithRetry("$host/api/users/$encoded") {
                    parameter("is_nickname", "1")
                    header(HttpHeaders.Accept, "application/json")
                }
                if (response.status == HttpStatusCode.NotFound) {
                    throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Shikimori user not found")
                }
                if (response.status == HttpStatusCode.Forbidden) {
                    throw ImportSourceException(ImportErrorCode.PRIVATE_OR_UNAVAILABLE, "Shikimori profile is private")
                }
                if (response.status.value in 200..299) {
                    val user = response.body<ShikimoriUserDto>()
                    return host to user
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: ImportSourceException) {
                throw e
            } catch (e: Exception) {
                lastException = e
            }
        }

        throw lastException ?: ImportSourceException(ImportErrorCode.NETWORK_ERROR, "Could not reach Shikimori")
    }

    private suspend fun requestWithRetry(
        url: String,
        block: io.ktor.client.request.HttpRequestBuilder.() -> Unit
    ): HttpResponse {
        var response = httpClient.get(url, block)
        var retryAttempt = 0
        while (response.status == HttpStatusCode.TooManyRequests && retryAttempt < 2) {
            retryAttempt++
            val waitSeconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
                ?: (retryAttempt * 2L)
            delay(waitSeconds.coerceIn(1L, 8L) * 1_000L)
            response = httpClient.get(url, block)
        }
        return response
    }
}
