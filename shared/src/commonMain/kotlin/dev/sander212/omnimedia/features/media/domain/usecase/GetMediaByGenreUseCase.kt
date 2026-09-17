package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository

class GetMediaByGenreUseCase(private val repository: MediaRepository) {
    suspend operator fun invoke(genreId: Int, page: Int): Result<List<MediaPreview>> = repository.getMediaByGenre(genreId, page)
}