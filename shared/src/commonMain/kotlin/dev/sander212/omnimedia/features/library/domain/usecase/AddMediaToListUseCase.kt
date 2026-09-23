package dev.sander212.omnimedia.features.library.domain.usecase

import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview

class AddMediaToListUseCase(private val repository: LibraryRepository) {
    suspend operator fun invoke(item: MediaPreview, listType: LibraryListType): Result<Unit> {
        return repository.addMediaToList(item, listType)
    }
}