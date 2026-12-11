package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

data class HomeMediaResult(
    val movies: List<MediaPreview>,
    val serials: List<MediaPreview>,
    val anime: List<MediaPreview>
)

class GetHomeMediaUseCase(
    private val repository: MediaRepository
) {
    suspend operator fun invoke(): Result<HomeMediaResult> {
        return try {
            coroutineScope {
                val moviesDeferred = async { repository.getTrendingMovies() }
                val serialsDeferred = async { repository.getTrendingSerials() }
                val animeDeferred = async { repository.getAnime() }

                val moviesRes = moviesDeferred.await()
                val serialsRes = serialsDeferred.await()
                val animeRes = animeDeferred.await()

                val movies = moviesRes.getOrDefault(emptyList())
                val serials = serialsRes.getOrDefault(emptyList())
                val anime = animeRes.getOrDefault(emptyList())

                val allFailed = moviesRes.isFailure && serialsRes.isFailure && animeRes.isFailure
                val allEmptyWithFailure = movies.isEmpty() && serials.isEmpty() && anime.isEmpty() &&
                    (moviesRes.isFailure || serialsRes.isFailure || animeRes.isFailure)

                if (allFailed || allEmptyWithFailure) {
                    val cause = moviesRes.exceptionOrNull()
                        ?: serialsRes.exceptionOrNull()
                        ?: animeRes.exceptionOrNull()
                        ?: Exception("Network error")
                    Result.failure(cause)
                } else if (movies.isEmpty() && serials.isEmpty() && anime.isEmpty()) {
                    Result.failure(Exception("Network error"))
                } else {
                    Result.success(HomeMediaResult(movies, serials, anime))
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}