package dev.sander212.omnimedia.features.media.presentation.list

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaByGenreUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaListUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MediaListScreenModel(
    private val getMediaListUseCase: GetMediaListUseCase,
    private val getMediaByGenreUseCase: GetMediaByGenreUseCase
) : StateScreenModel<MediaListState>(MediaListState()) {

    private var currentType: MediaType? = null
    private var currentGenreId: Int? = null

    fun onEvent(event: MediaListEvent) {
        when (event) {
            is MediaListEvent.OnInit -> {
                if (state.value.items.isEmpty()) {
                    currentType = event.type
                    currentGenreId = event.genreId
                    loadMedia(page = 1, isLoadMore = false)
                }
            }
            is MediaListEvent.LoadMore -> {
                if (!state.value.isLoadingMore && !state.value.isEndOfPagination) {
                    loadMedia(page = state.value.currentPage + 1, isLoadMore = true)
                }
            }
        }
    }

    private fun loadMedia(page: Int, isLoadMore: Boolean) {
        if (isLoadMore) {
            mutableState.update { it.copy(isLoadingMore = true) }
        } else {
            mutableState.update { it.copy(isLoading = true, error = null) }
        }

        screenModelScope.launch {
            val result = if (currentGenreId != null) {
                getMediaByGenreUseCase(currentGenreId!!, page)
            } else if (currentType != null) {
                getMediaListUseCase(currentType!!, page)
            } else {
                Result.failure(Exception("No parameters provided"))
            }

            result.fold(
                onSuccess = { newItems ->
                    mutableState.update {
                        it.copy(
                            items = if (isLoadMore) it.items + newItems else newItems,
                            isLoading = false,
                            isLoadingMore = false,
                            currentPage = page,
                            isEndOfPagination = newItems.isEmpty()
                        )
                    }
                },
                onFailure = { error ->
                    mutableState.update {
                        it.copy(isLoading = false, isLoadingMore = false, error = error.message)
                    }
                }
            )
        }
    }
}