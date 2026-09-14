package dev.sander212.omnimedia.features.media.domain.repository

import dev.sander212.omnimedia.features.media.domain.model.MediaItem

interface MediaRepository {
    suspend fun getTrendingMovies(): Result<List<MediaItem>>
    suspend fun getTrendingSerials(): Result<List<MediaItem>>
    suspend fun getAnime(): Result<List<MediaItem>>
}