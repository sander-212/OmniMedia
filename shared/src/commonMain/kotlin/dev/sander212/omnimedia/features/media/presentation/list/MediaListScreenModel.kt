package dev.sander212.omnimedia.features.media.presentation.list

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaListUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MediaListScreenModel(
    private val getMediaListUseCase: GetMediaListUseCase
) : StateScreenModel<MediaListState>(MediaListState()) {

    fun onEvent(event: MediaListEvent) {
        when (event) {
            is MediaListEvent.OnInit -> {
                mutableState.update { it.copy(isLoading = true, title = event.type.title) }
                loadPage(event.type, 1)
            }
            is MediaListEvent.LoadMore -> {
                val state = mutableState.value
                if (state.isLoadingMore || state.isEndOfPagination || state.isLoading) return

                mutableState.update { it.copy(isLoadingMore = true) }
                loadPage(event.type, state.page + 1)
            }
            MediaListEvent.OnBackClicked -> { /* Опрацюємо в UI */ }
        }
    }

    private fun loadPage(type: dev.sander212.omnimedia.features.media.domain.model.MediaType, page: Int) {
        screenModelScope.launch {
            getMediaListUseCase(type, page).fold(
                onSuccess = { newItems ->
                    mutableState.update { currentState ->
                        currentState.copy(
                            isLoading = false,
                            isLoadingMore = false,
                            isEndOfPagination = newItems.isEmpty(),
                            page = page,
                            items = if (page == 1) newItems else currentState.items + newItems
                        )
                    }
                },
                onFailure = { error ->
                    mutableState.update { it.copy(isLoading = false, isLoadingMore = false, error = error.message) }
                }
            )
        }
    }
}