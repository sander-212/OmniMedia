package dev.sander212.omnimedia.features.media.data.repository

import dev.sander212.omnimedia.features.media.data.mapper.toDomain
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponse
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponseDto
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.domain.model.SearchFilters
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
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
            val response = httpClient.get("trending/all/week") {
                parameter("include_adult", "false")
            }.body<MediaListResponse>()

            val items = response.results
                .filter { it.title != null || it.name != null }
                .filter { dto ->
                    val titleLower = (dto.title ?: dto.name ?: "").lowercase()
                    !titleLower.contains("hentai") && !titleLower.contains("porn")
                }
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
                    try {
                        httpClient.get("discover/tv") {
                            parameter("with_genres", genreId.toString())
                            parameter("page", page)
                            parameter("sort_by", "popularity.desc")
                            parameter("include_adult", "false")
                            parameter("without_keywords", ADULT_KEYWORDS)
                        }.body<MediaListResponse>()
                    } catch (e: Exception) { null }
                }
                val movieDeferred = async {
                    try {
                        httpClient.get("discover/movie") {
                            parameter("with_genres", genreId.toString())
                            parameter("page", page)
                            parameter("sort_by", "popularity.desc")
                            parameter("include_adult", "false")
                            parameter("without_keywords", ADULT_KEYWORDS)
                        }.body<MediaListResponse>()
                    } catch (e: Exception) { null }
                }

                val tvResults = tvDeferred.await()?.results ?: emptyList()
                val movieResults = movieDeferred.await()?.results ?: emptyList()

                val combined = (tvResults + movieResults)
                    .filter { dto ->
                        val titleLower = (dto.title ?: dto.name ?: "").lowercase()
                        !titleLower.contains("hentai") && !titleLower.contains("porn")
                    }
                    .sortedByDescending { it.popularity ?: 0.0 }
                    .map { it.toDomain() }
                    .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }

                Result.success(combined)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun searchMedia(
        query: String,
        categoryIndex: Int,
        page: Int,
        filters: SearchFilters?
    ): Result<List<MediaPreview>> {
        return try {
            val rawResults = if (query.isNotBlank()) {
                val response = when (categoryIndex) {
                    1 -> httpClient.get("search/movie") {
                        parameter("query", query)
                        parameter("page", page)
                        parameter("include_adult", "false")
                    }.body<MediaListResponse>()
                    2 -> httpClient.get("search/tv") {
                        parameter("query", query)
                        parameter("page", page)
                        parameter("include_adult", "false")
                    }.body<MediaListResponse>()
                    else -> httpClient.get("search/multi") {
                        parameter("query", query)
                        parameter("page", page)
                        parameter("include_adult", "false")
                    }.body<MediaListResponse>()
                }
                response.results
            } else {
                coroutineScope {
                    val movieGenreParam = filters?.genres?.joinToString(",")?.takeIf { it.isNotEmpty() }
                    val tvGenreParam = filters?.genres?.map { id ->
                        when (id) {
                            28, 12 -> 10759
                            878, 14 -> 10765
                            10752 -> 10768
                            else -> id
                        }
                    }?.toSet()?.joinToString(",")?.takeIf { it.isNotEmpty() }

                    val yearParam = filters?.exactYear?.takeIf { it.isNotEmpty() }
                    val dateGte = filters?.decade?.let { "$it-01-01" }
                    val dateLte = filters?.decade?.let { "${it + 9}-12-31" }

                    val rawCert = filters?.certification?.takeIf { it.isNotEmpty() }

                    val movieCert = when (rawCert) {
                        "TV-14" -> "PG-13"
                        "TV-MA" -> "R"
                        else -> rawCert
                    }

                    val tvCert = when (rawCert) {
                        "PG-13" -> "TV-14"
                        "R", "NC-17" -> "TV-MA"
                        "PG" -> "TV-PG"
                        "G" -> "TV-G"
                        else -> rawCert
                    }

                    val movieDeferred = async {
                        if (categoryIndex == 2 || categoryIndex == 3) return@async emptyList<MediaListResponseDto>()
                        try {
                            httpClient.get("discover/movie") {
                                parameter("page", page)
                                parameter("sort_by", "popularity.desc")
                                parameter("include_adult", "false")
                                parameter("without_keywords", ADULT_KEYWORDS)

                                movieGenreParam?.let { parameter("with_genres", it) }
                                yearParam?.let { parameter("primary_release_year", it) }
                                dateGte?.let { parameter("primary_release_date.gte", it) }
                                dateLte?.let { parameter("primary_release_date.lte", it) }

                                movieCert?.let {
                                    parameter("certification_country", "US")
                                    parameter("certification", it)
                                }
                            }.body<MediaListResponse>().results
                        } catch (e: Exception) {
                            emptyList()
                        }
                    }

                    val tvDeferred = async {
                        if (categoryIndex == 1) return@async emptyList<MediaListResponseDto>()
                        try {
                            httpClient.get("discover/tv") {
                                parameter("page", page)
                                parameter("sort_by", "popularity.desc")
                                parameter("include_adult", "false")

                                if (categoryIndex == 3) {
                                    parameter("with_original_language", "ja")
                                    parameter("with_keywords", ANIME_KEYWORD)
                                    parameter("without_keywords", ADULT_KEYWORDS)
                                    val animeGenres = if (tvGenreParam != null) "$tvGenreParam,16" else "16"
                                    parameter("with_genres", animeGenres)
                                } else {
                                    tvGenreParam?.let { parameter("with_genres", it) }
                                    if (categoryIndex == 2) {
                                        parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
                                    } else {
                                        parameter("without_keywords", ADULT_KEYWORDS)
                                    }
                                }

                                yearParam?.let { parameter("first_air_date_year", it) }
                                dateGte?.let { parameter("first_air_date.gte", it) }
                                dateLte?.let { parameter("first_air_date.lte", it) }

                                tvCert?.let {
                                    parameter("certification_country", "US")
                                    parameter("certification", it)
                                }
                            }.body<MediaListResponse>().results
                        } catch (e: Exception) {
                            emptyList()
                        }
                    }

                    (movieDeferred.await() + tvDeferred.await()).sortedByDescending { it.popularity ?: 0.0 }
                }
            }

            var filtered = rawResults.filter { it.title != null || it.name != null }

            filtered = filtered.filter { dto ->
                val titleLower = (dto.title ?: dto.name ?: "").lowercase()
                !titleLower.contains("hentai") && !titleLower.contains("porn")
            }

            if (query.isNotBlank()) {
                filtered = filtered.filter { dto ->
                    val isAnime = dto.originalLanguage == "ja" && dto.genreIds?.contains(16) == true
                    when (categoryIndex) {
                        2 -> !isAnime
                        3 -> isAnime
                        else -> true
                    }
                }

                if (filters != null) {
                    filtered = filtered.filter { dto ->
                        val matchGenre = if (filters.genres.isEmpty()) true else dto.genreIds?.any { it in filters.genres } == true
                        val dateString = dto.releaseDate ?: dto.firstAirDate ?: ""
                        val releaseYear = dateString.substringBefore("-").toIntOrNull()
                        val matchYear = when {
                            filters.exactYear.isNotEmpty() -> releaseYear?.toString() == filters.exactYear
                            filters.decade != null -> releaseYear != null && releaseYear in filters.decade until (filters.decade + 10)
                            else -> true
                        }
                        matchGenre && matchYear
                    }
                }
            }

            val items = filtered
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") }

            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}