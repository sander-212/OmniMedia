package dev.sander212.omnimedia.features.library.presentation.list

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LibraryListDetailsState(
    val items: List<MediaPreview> = emptyList(),
    val isLoading: Boolean = true
)

class LibraryListDetailsScreenModel(
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase
) : StateScreenModel<LibraryListDetailsState>(LibraryListDetailsState()) {

    private var loadJob: Job? = null

    fun loadList(listType: LibraryListType, mediaType: MediaType, userId: String? = null) {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            getLibraryItemsUseCase(userId).collectLatest { allItems ->
                val filtered = allItems
                    .filter { it.listType == listType && it.mediaType == mediaType.name }
                    .sortedByDescending { it.addedAt }
                    .map { libraryItem ->
                        MediaPreview(
                            id = libraryItem.mediaId,
                            title = libraryItem.title,
                            posterUrl = libraryItem.posterUrl,
                            rating = libraryItem.rating,
                            isMovie = libraryItem.isMovie ?: (libraryItem.mediaType == MediaType.MOVIE.name),
                            mediaType = MediaType.valueOf(libraryItem.mediaType)
                        )
                    }

                mutableState.update { it.copy(items = filtered, isLoading = false) }
            }
        }
    }
}
