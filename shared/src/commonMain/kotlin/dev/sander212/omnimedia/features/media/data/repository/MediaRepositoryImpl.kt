package dev.sander212.omnimedia.features.media.data.repository

import dev.sander212.omnimedia.features.media.data.mapper.toDomain
import dev.sander212.omnimedia.features.media.data.remote.dto.TmdbResponse
import dev.sander212.omnimedia.features.media.domain.model.MediaItem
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

    override suspend fun getTrendingMovies(): Result<List<MediaItem>> {
        return try {
            val response = httpClient.get("trending/movie/week").body<TmdbResponse>()
            val items = response.results.map { it.toDomain() }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTrendingSerials(): Result<List<MediaItem>> {
        return try {
            val response = httpClient.get("trending/tv/week").body<TmdbResponse>()
            val items = response.results.map { it.toDomain() }
            Result.success(items)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getAnime(): Result<List<MediaItem>> {
        return try {
            coroutineScope {
                val tvAnimeDeferred = async {
                    httpClient.get("discover/tv") {
                        parameter("with_genres", "16")
                        parameter("with_original_language", "ja")
                        parameter("sort_by", "popularity.desc")
                    }.body<TmdbResponse>()
                }

                val movieAnimeDeferred = async {
                    httpClient.get("discover/movie") {
                        parameter("with_genres", "16")
                        parameter("with_original_language", "ja")
                        parameter("sort_by", "popularity.desc")
                    }.body<TmdbResponse>()
                }

                val tvAnime = tvAnimeDeferred.await().results
                val movieAnime = movieAnimeDeferred.await().results

                val combinedAnime = (tvAnime + movieAnime)
                    .sortedByDescending { it.popularity ?: 0.0 }
                    .take(20)
                    .map { it.toDomain() }

                Result.success(combinedAnime)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}