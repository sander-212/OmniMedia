package dev.sander212.omnimedia.features.library.domain.usecase

import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository

class RemoveMediaFromListUseCase(private val repository: LibraryRepository) {
    suspend operator fun invoke(mediaId: Int, isMovie: Boolean): Result<Unit> {
        return repository.removeMediaFromList(mediaId, isMovie)
    }
}