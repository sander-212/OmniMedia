package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.SearchFilters
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository

class SearchMediaUseCase(private val repository: MediaRepository) {
    suspend operator fun invoke(
        query: String,
        categoryIndex: Int,
        filters: SearchFilters? = null,
        page: Int = 1
    ): Result<List<MediaPreview>> {
        return repository.searchMedia(query, categoryIndex, page, filters)
    }
}