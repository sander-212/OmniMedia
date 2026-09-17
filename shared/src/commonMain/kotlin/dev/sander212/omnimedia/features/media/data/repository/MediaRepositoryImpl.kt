package dev.sander212.omnimedia.features.media.data.repository

import dev.sander212.omnimedia.features.media.data.mapper.toDomain
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponse
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

class MediaRepositoryImpl(
    private val httpClient: HttpClient
) : MediaRepository {

    private val ANIME_KEYWORD = "210024"
    private val ADULT_KEYWORDS = "209714,11059,195669"
    private val ANIME_AND_ADULT_KEYWORDS = "$ANIME_KEYWORD,$ADULT_KEYWORDS"

    override suspend fun getTrendingMovies(): Result<List<MediaPreview>> {
        return try {
            val response = httpClient.get("discover/movie") {
                parameter("sort_by", "popularity.desc")
                parameter("include_adult", "false")
                parameter("vote_count.gte", "50")
                parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
            }.body<MediaListResponse>()
            val items = response.results
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTrendingSerials(): Result<List<MediaPreview>> {
        return try {
            val response = httpClient.get("discover/tv") {
                parameter("sort_by", "popularity.desc")
                parameter("include_adult", "false")
                parameter("vote_count.gte", "50")
                parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
            }.body<MediaListResponse>()
            val items = response.results
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getAnime(): Result<List<MediaPreview>> {
        return try {
            coroutineScope {
                val tvAnimeDeferred = async {
                    httpClient.get("discover/tv") {
                        parameter("with_genres", "16")
                        parameter("with_original_language", "ja")
                        parameter("with_keywords", ANIME_KEYWORD)
                        parameter("without_keywords", ADULT_KEYWORDS)
                        parameter("sort_by", "popularity.desc")
                        parameter("include_adult", "false")
                        parameter("vote_count.gte", "50")
                    }.body<MediaListResponse>()
                }

                val movieAnimeDeferred = async {
                    httpClient.get("discover/movie") {
                        parameter("with_genres", "16")
                        parameter("with_original_language", "ja")
                        parameter("with_keywords", ANIME_KEYWORD)
                        parameter("without_keywords", ADULT_KEYWORDS)
                        parameter("sort_by", "popularity.desc")
                        parameter("include_adult", "false")
                        parameter("vote_count.gte", "50")
                    }.body<MediaListResponse>()
                }

                val tvAnime = tvAnimeDeferred.await().results
                val movieAnime = movieAnimeDeferred.await().results

                val combinedAnime = (tvAnime + movieAnime)
                    .sortedByDescending { it.popularity ?: 0.0 }
                    .take(20)
                    .map { it.toDomain() }
                    .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }

                Result.success(combinedAnime)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMediaDetails(id: Int, isMovie: Boolean): Result<MediaDetail> {
        return try {
            val path = if (isMovie) "movie/$id" else "tv/$id"
            val response = httpClient.get(path) {
                parameter("append_to_response", "credits,videos")
            }.body<MediaDetailDto>()

            Result.success(response.toDomain())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMediaList(type: MediaType, page: Int): Result<List<MediaPreview>> {
        return try {
            val response = when (type) {
                MediaType.MOVIE -> httpClient.get("discover/movie") {
                    parameter("page", page)
                    parameter("sort_by", "popularity.desc")
                    parameter("include_adult", "false")
                    parameter("vote_count.gte", "50")
                    parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
                }.body<MediaListResponse>()

                MediaType.SERIAL -> httpClient.get("discover/tv") {
                    parameter("page", page)
                    parameter("sort_by", "popularity.desc")
                    parameter("include_adult", "false")
                    parameter("vote_count.gte", "50")
                    parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
                }.body<MediaListResponse>()

                MediaType.ANIME -> httpClient.get("discover/tv") {
                    parameter("page", page)
                    parameter("with_genres", "16")
                    parameter("with_original_language", "ja")
                    parameter("with_keywords", ANIME_KEYWORD)
                    parameter("without_keywords", ADULT_KEYWORDS)
                    parameter("sort_by", "popularity.desc")
                    parameter("include_adult", "false")
                    parameter("vote_count.gte", "50")
                }.body<MediaListResponse>()
            }
            val items = response.results
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTrendingAll(): Result<List<MediaPreview>> {
        return try {
            val response = httpClient.get("trending/all/week").body<MediaListResponse>()
            val items = response.results
                .filter { it.title != null || it.name != null }
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMediaByGenre(genreId: Int, page: Int): Result<List<MediaPreview>> {
        return try {
            coroutineScope {
                val tvDeferred = async {
                    httpClient.get("discover/tv") {
                        parameter("with_genres", genreId.toString())
                        parameter("page", page)
                        parameter("sort_by", "popularity.desc")
                    }.body<MediaListResponse>()
                }
                val movieDeferred = async {
                    httpClient.get("discover/movie") {
                        parameter("with_genres", genreId.toString())
                        parameter("page", page)
                        parameter("sort_by", "popularity.desc")
                    }.body<MediaListResponse>()
                }

                val combined = (tvDeferred.await().results + movieDeferred.await().results)
                    .sortedByDescending { it.popularity ?: 0.0 }
                    .map { it.toDomain() }
                    .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }

                Result.success(combined)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun searchMedia(query: String, categoryIndex: Int, page: Int): Result<List<MediaPreview>> {
        return try {
            val response = when (categoryIndex) {
                1 -> httpClient.get("search/movie") {
                    parameter("query", query)
                    parameter("page", page)
                }.body<MediaListResponse>()

                2 -> httpClient.get("search/tv") {
                    parameter("query", query)
                    parameter("page", page)
                }.body<MediaListResponse>()

                else -> httpClient.get("search/multi") {
                    parameter("query", query)
                    parameter("page", page)
                }.body<MediaListResponse>()
            }

            var rawResults = response.results.filter { it.title != null || it.name != null }

            rawResults = rawResults.filter { dto ->
                val isAnime = dto.originalLanguage == "ja" && dto.genreIds?.contains(16) == true

                when (categoryIndex) {
                    2 -> !isAnime
                    3 -> isAnime
                    else -> true
                }
            }

            val items = rawResults
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") }

            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}