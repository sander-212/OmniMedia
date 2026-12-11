package dev.sander212.omnimedia.features.importer.data.remote

import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.parser.ExternalListParsers
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable
import kotlin.math.roundToInt

class ImportSourceException(
    val code: ImportErrorCode,
    override val message: String
) : Exception(message)

enum class ImportErrorCode {
    USER_NOT_FOUND,
    EMPTY_LIST,
    PRIVATE_OR_UNAVAILABLE,
    NETWORK_ERROR
}

@Serializable
private data class AniListGraphQlRequest(
    val query: String,
    val variables: Map<String, String>
)

@Serializable
private data class AniListGraphQlResponse(
    val data: AniListDataDto? = null,
    val errors: List<AniListErrorDto>? = null
)

@Serializable
private data class AniListErrorDto(
    val message: String? = null,
    val status: Int? = null
)

@Serializable
private data class AniListDataDto(
    val MediaListCollection: AniListCollectionDto? = null,
    val User: AniListUserDto? = null
)

@Serializable
private data class AniListUserDto(
    val favourites: AniListFavouritesDto? = null
)

@Serializable
private data class AniListFavouritesDto(
    val anime: AniListFavouriteNodesDto? = null
)

@Serializable
private data class AniListFavouriteNodesDto(
    val nodes: List<AniListIdNodeDto> = emptyList()
)

@Serializable
private data class AniListIdNodeDto(
    val id: Int
)

@Serializable
private data class AniListCollectionDto(
    val lists: List<AniListListGroupDto> = emptyList()
)

@Serializable
private data class AniListListGroupDto(
    val name: String? = null,
    val status: String? = null,
    val entries: List<AniListEntryDto> = emptyList()
)

@Serializable
private data class AniListEntryDto(
    val status: String? = null,
    val score: Double? = null,
    val media: AniListMediaDto? = null
)

@Serializable
private data class AniListMediaDto(
    val id: Int,
    val idMal: Int? = null,
    val format: String? = null,
    val seasonYear: Int? = null,
    val startDate: AniListFuzzyDateDto? = null,
    val title: AniListTitleDto? = null,
    val synonyms: List<String>? = null
)

@Serializable
private data class AniListFuzzyDateDto(
    val year: Int? = null
)

@Serializable
private data class AniListTitleDto(
    val english: String? = null,
    val romaji: String? = null,
    val native: String? = null
)

class AniListApiClient(
    private val httpClient: HttpClient
) {
    companion object {
        private const val ENDPOINT = "https://graphql.anilist.co"
        private const val QUERY = """
            query (${'$'}userName: String!) {
              MediaListCollection(userName: ${'$'}userName, type: ANIME) {
                lists {
                  name
                  status
                  entries {
                    status
                    score(format: POINT_10)
                    media {
                      id
                      idMal
                      format
                      seasonYear
                      startDate { year }
                      title {
                        english
                        romaji
                        native
                      }
                      synonyms
                    }
                  }
                }
              }
              User(name: ${'$'}userName) {
                favourites {
                  anime(page: 1, perPage: 50) {
                    nodes { id }
                  }
                }
              }
            }
        """
    }

    suspend fun fetchUserAnimeList(rawUsername: String): ParsedSourceBatch {
        val cleanUsername = rawUsername.trim()
            .removePrefix("@")
            .replace(Regex("""^https?://""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^www\.""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^anilist\.co/user/""", RegexOption.IGNORE_CASE), "")
            .substringBefore("/")
            .substringBefore("?")
            .trim()

        if (cleanUsername.isBlank()) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "Empty username")
        }

        suspend fun executeQuery() = httpClient.post(ENDPOINT) {
            contentType(ContentType.Application.Json)
            header(HttpHeaders.Accept, "application/json")
            setBody(
                AniListGraphQlRequest(
                    query = QUERY,
                    variables = mapOf("userName" to cleanUsername)
                )
            )
        }

        var response = executeQuery()
        var retryAttempt = 0
        while (response.status == HttpStatusCode.TooManyRequests && retryAttempt < 2) {
            retryAttempt++
            val waitSeconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
                ?: (retryAttempt * 2L)
            delay(waitSeconds.coerceIn(1L, 8L) * 1_000L)
            response = executeQuery()
        }

        if (response.status == HttpStatusCode.NotFound) {
            throw ImportSourceException(ImportErrorCode.USER_NOT_FOUND, "AniList user not found")
        }
        if (response.status == HttpStatusCode.TooManyRequests || response.status.value >= 500) {
            throw ImportSourceException(
                ImportErrorCode.NETWORK_ERROR,
                "AniList temporarily unavailable (HTTP ${response.status.value})"
            )
        }

        val payload = runCatching { response.body<AniListGraphQlResponse>() }.getOrNull()
            ?: throw ImportSourceException(
                code = if (response.status.value in 200..299) ImportErrorCode.PRIVATE_OR_UNAVAILABLE else ImportErrorCode.NETWORK_ERROR,
                message = "AniList returned HTTP ${response.status.value}"
            )
        val firstError = payload.errors?.firstOrNull()
        if (payload.data?.MediaListCollection == null) {
            val isNotFound = firstError?.status == 404 ||
                firstError?.message?.contains("not found", ignoreCase = true) == true
            throw ImportSourceException(
                code = if (isNotFound) ImportErrorCode.USER_NOT_FOUND else ImportErrorCode.PRIVATE_OR_UNAVAILABLE,
                message = firstError?.message ?: "Could not fetch AniList profile"
            )
        }

        val favouriteIds = payload.data.User?.favourites?.anime?.nodes
            ?.map { it.id }
            ?.toSet()
            .orEmpty()

        val entries = mutableListOf<ParsedImportEntry>()
        payload.data.MediaListCollection.lists.forEach { group ->
            group.entries.forEach { item ->
                val media = item.media ?: return@forEach
                val english = media.title?.english?.trim()?.takeIf { it.isNotBlank() }
                val romaji = media.title?.romaji?.trim()?.takeIf { it.isNotBlank() }
                val native = media.title?.native?.trim()?.takeIf { it.isNotBlank() }
                val primaryTitle = english ?: romaji ?: native ?: return@forEach

                val altTitles = buildList {
                    if (romaji != null && !romaji.equals(primaryTitle, ignoreCase = true)) add(romaji)
                    if (english != null && !english.equals(primaryTitle, ignoreCase = true)) add(english)
                    media.synonyms.orEmpty()
                        .map { it.trim() }
                        .filter { it.length >= 2 && !it.equals(primaryTitle, ignoreCase = true) }
                        .take(2)
                        .forEach { add(it) }
                }.distinct()

                val statusStr = item.status ?: group.status.orEmpty()
                val mappedList = if (media.id in favouriteIds) {
                    LibraryListType.FAVORITES
                } else {
                    ExternalListParsers.mapExternalStatus(statusStr, LibraryListType.WATCHED)
                }

                val hint = if (media.format.equals("MOVIE", ignoreCase = true)) {
                    ImportMediaTypeHint.ANIME_MOVIE
                } else {
                    ImportMediaTypeHint.ANIME_SERIES
                }

                val score = item.score?.takeIf { it > 0.0 }?.roundToInt()?.coerceIn(1, 10)
                val year = media.seasonYear ?: media.startDate?.year

                entries.add(
                    ParsedImportEntry(
                        sourceKey = "anilist_${media.id}",
                        title = primaryTitle,
                        alternativeTitles = altTitles,
                        year = year,
                        mediaTypeHint = hint,
                        targetList = mappedList,
                        userRating = score,
                        isLiked = media.id in favouriteIds
                    )
                )
            }
        }

        if (entries.isEmpty()) {
            throw ImportSourceException(ImportErrorCode.EMPTY_LIST, "No anime entries found")
        }

        return ExternalListParsers.finalizeBatch(
            source = ImportSource.ANILIST,
            sourceLabel = "AniList • @$cleanUsername",
            rawEntries = entries
        )
    }
}
