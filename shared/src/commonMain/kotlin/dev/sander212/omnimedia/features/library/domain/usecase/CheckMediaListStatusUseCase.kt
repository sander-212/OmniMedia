package dev.sander212.omnimedia.features.library.domain.usecase

import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.library.presentation.LibraryListType

class CheckMediaListStatusUseCase(private val repository: LibraryRepository) {
    suspend operator fun invoke(mediaId: Int, isMovie: Boolean): Result<LibraryListType?> {
        return repository.getMediaListType(mediaId, isMovie)
    }
}