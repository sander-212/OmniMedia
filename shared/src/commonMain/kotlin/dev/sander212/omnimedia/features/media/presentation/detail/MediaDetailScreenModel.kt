package dev.sander212.omnimedia.features.media.presentation.detail

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaDetailUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MediaDetailScreenModel(
    private val getMediaDetailUseCase: GetMediaDetailUseCase
) : StateScreenModel<MediaDetailState>(MediaDetailState()) {

    fun onEvent(event: MediaDetailEvent) {
        when (event) {
            is MediaDetailEvent.OnInit -> {
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, mediaPreview = event.item, error = null) }

                    getMediaDetailUseCase(event.item.id, event.item.isMovie).fold(
                        onSuccess = { resultDetail ->
                            mutableState.update { it.copy(isLoading = false, detail = resultDetail) }
                        },
                        onFailure = { error ->
                            mutableState.update { it.copy(isLoading = false, error = error.message) }
                        }
                    )
                }
            }
            MediaDetailEvent.OnBackClicked -> { /* Обробляється в Screen через Navigator */ }
            MediaDetailEvent.OnAddToListClicked -> { /* TODO */ }
            MediaDetailEvent.OnTrailerClicked -> { /* TODO */ }
            MediaDetailEvent.OnWriteReviewClicked -> { /* TODO */ }
        }
    }
}