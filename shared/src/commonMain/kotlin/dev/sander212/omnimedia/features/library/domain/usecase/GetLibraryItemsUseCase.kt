package dev.sander212.omnimedia.features.library.domain.usecase

import dev.sander212.omnimedia.features.library.domain.model.LibraryItem
import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import kotlinx.coroutines.flow.Flow

class GetLibraryItemsUseCase(private val repository: LibraryRepository) {
    operator fun invoke(userId: String? = null): Flow<List<LibraryItem>> {
        return if (userId.isNullOrBlank()) {
            repository.getLibraryItemsFlow()
        } else {
            repository.getUserLibraryItemsFlow(userId)
        }
    }
}
