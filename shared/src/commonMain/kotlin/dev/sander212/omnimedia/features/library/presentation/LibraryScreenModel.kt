package dev.sander212.omnimedia.features.library.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.library.domain.model.LibraryItem
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LibraryScreenModel(
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase
) : StateScreenModel<LibraryState>(LibraryState()) {

    private var allLibraryItems: List<LibraryItem> = emptyList()
    private var loadJob: Job? = null
    private var currentUserId: String? = null

    init {
        observeLibrary(userId = null)
    }

    fun loadForUser(userId: String?, initialCategoryIndex: Int = 0) {
        mutableState.update { it.copy(selectedCategoryIndex = initialCategoryIndex) }
        if (currentUserId != userId || loadJob == null) {
            currentUserId = userId
            observeLibrary(userId = userId)
        } else {
            updateCountsForCurrentTab()
        }
    }

    private fun observeLibrary(userId: String?) {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            getLibraryItemsUseCase(userId).collectLatest { items ->
                allLibraryItems = items
                updateCountsForCurrentTab()
            }
        }
    }

    fun onEvent(event: LibraryEvent) {
        when (event) {
            is LibraryEvent.OnCategorySelected -> {
                mutableState.update { it.copy(selectedCategoryIndex = event.index) }
                updateCountsForCurrentTab()
            }
        }
    }

    private fun updateCountsForCurrentTab() {
        val currentMediaType = when (state.value.selectedCategoryIndex) {
            0 -> MediaType.MOVIE.name
            1 -> MediaType.SERIAL.name
            2 -> MediaType.ANIME.name
            else -> MediaType.MOVIE.name
        }

        val filteredItems = allLibraryItems.filter { it.mediaType == currentMediaType }

        mutableState.update { currentState ->
            currentState.copy(
                favoritesCount = filteredItems.count { it.listType == LibraryListType.FAVORITES },
                planToWatchCount = filteredItems.count { it.listType == LibraryListType.PLAN_TO_WATCH },
                watchedCount = filteredItems.count { it.listType == LibraryListType.WATCHED },
                droppedCount = filteredItems.count { it.listType == LibraryListType.DROPPED }
            )
        }
    }
}
