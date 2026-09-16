package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository

class GetMediaListUseCase(private val repository: MediaRepository) {
    suspend operator fun invoke(type: MediaType, page: Int): Result<List<MediaPreview>> {
        return repository.getMediaList(type, page)
    }
}