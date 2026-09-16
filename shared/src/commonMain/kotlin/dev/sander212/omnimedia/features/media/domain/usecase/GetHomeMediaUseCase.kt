package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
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

                val movies = moviesDeferred.await().getOrDefault(emptyList())
                val serials = serialsDeferred.await().getOrDefault(emptyList())
                val anime = animeDeferred.await().getOrDefault(emptyList())

                Result.success(HomeMediaResult(movies, serials, anime))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}