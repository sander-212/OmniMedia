package dev.sander212.omnimedia.features.media.presentation.detail

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.library.domain.usecase.AddMediaToListUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.CheckMediaListStatusUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.RemoveMediaFromListUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaDetailUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MediaDetailScreenModel(
    private val getMediaDetailUseCase: GetMediaDetailUseCase,
    private val addMediaToListUseCase: AddMediaToListUseCase,
    private val checkMediaListStatusUseCase: CheckMediaListStatusUseCase,
    private val removeMediaFromListUseCase: RemoveMediaFromListUseCase
) : StateScreenModel<MediaDetailState>(MediaDetailState()) {

    fun onEvent(event: MediaDetailEvent) {
        when (event) {
            is MediaDetailEvent.OnInit -> {
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, mediaPreview = event.item, error = null) }

                    val detailJob = launch {
                        getMediaDetailUseCase(event.item.id, event.item.isMovie).fold(
                            onSuccess = { resultDetail ->
                                mutableState.update { it.copy(detail = resultDetail) }
                            },
                            onFailure = { error ->
                                mutableState.update { it.copy(error = error.message) }
                            }
                        )
                    }

                    val statusJob = launch {
                        checkMediaListStatusUseCase(event.item.id).fold(
                            onSuccess = { listType ->
                                mutableState.update { it.copy(addedToListType = listType) }
                            },
                            onFailure = {
                                // Ігноруємо помилку, просто вважаємо, що фільму немає в списку
                            }
                        )
                    }

                    detailJob.join()
                    statusJob.join()
                    mutableState.update { it.copy(isLoading = false) }
                }
            }

            is MediaDetailEvent.SetAddSheetVisibility -> {
                mutableState.update { it.copy(isAddSheetVisible = event.isVisible) }
            }

            is MediaDetailEvent.OnConfirmAddToList -> {
                mutableState.update { it.copy(isAddSheetVisible = false, isAddingToList = true) }
                screenModelScope.launch {
                    val item = state.value.mediaPreview ?: return@launch
                    addMediaToListUseCase(item, event.listType).fold(
                        onSuccess = {
                            mutableState.update {
                                it.copy(
                                    isAddingToList = false,
                                    addedToListType = event.listType,
                                    addSuccessMessage = "Успішно збережено!"
                                )
                            }
                        },
                        onFailure = { err ->
                            mutableState.update { it.copy(isAddingToList = false, error = err.message) }
                        }
                    )
                }
            }

            is MediaDetailEvent.OnRemoveFromList -> {
                mutableState.update { it.copy(isAddSheetVisible = false, isAddingToList = true) }
                screenModelScope.launch {
                    val item = state.value.mediaPreview ?: return@launch
                    removeMediaFromListUseCase(item.id).fold(
                        onSuccess = {
                            mutableState.update {
                                it.copy(
                                    isAddingToList = false,
                                    addedToListType = null,
                                    addSuccessMessage = "Видалено зі списку"
                                )
                            }
                        },
                        onFailure = { err ->
                            mutableState.update { it.copy(isAddingToList = false, error = err.message) }
                        }
                    )
                }
            }

            is MediaDetailEvent.ClearMessages -> {
                mutableState.update { it.copy(addSuccessMessage = null, error = null) }
            }

            MediaDetailEvent.OnBackClicked -> { }
            MediaDetailEvent.OnTrailerClicked -> { }
            MediaDetailEvent.OnWriteReviewClicked -> { }
        }
    }
}