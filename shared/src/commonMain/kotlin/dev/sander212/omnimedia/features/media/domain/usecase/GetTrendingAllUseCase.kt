package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository

class GetTrendingAllUseCase(private val repository: MediaRepository) {
    suspend operator fun invoke(): Result<List<MediaPreview>> = repository.getTrendingAll()
}