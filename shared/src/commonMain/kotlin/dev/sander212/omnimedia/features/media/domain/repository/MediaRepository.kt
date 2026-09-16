package dev.sander212.omnimedia.features.media.domain.repository

import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType

interface MediaRepository {
    suspend fun getTrendingMovies(): Result<List<MediaPreview>>
    suspend fun getTrendingSerials(): Result<List<MediaPreview>>
    suspend fun getAnime(): Result<List<MediaPreview>>
    suspend fun getMediaDetails(id: Int, isMovie: Boolean): Result<MediaDetail>
    suspend fun getMediaList(type: MediaType, page: Int): Result<List<MediaPreview>>
}