package dev.sander212.omnimedia.features.media.presentation.actor

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.media.domain.usecase.GetActorDetailUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ActorDetailScreenModel(
    private val getActorDetailUseCase: GetActorDetailUseCase
) : StateScreenModel<ActorDetailState>(ActorDetailState()) {

    private var loadedActorId: Int = 0

    fun onEvent(event: ActorDetailEvent) {
        when (event) {
            is ActorDetailEvent.OnInit -> {
                if (loadedActorId == event.actorId && state.value.detail != null) {
                    return
                }
                loadedActorId = event.actorId
                mutableState.update {
                    it.copy(
                        isLoading = true,
                        actorId = event.actorId,
                        name = event.initialName,
                        profileUrl = event.initialImageUrl,
                        selectedFilter = ActorMediaFilter.ALL,
                        error = null
                    )
                }
                loadActor(event.actorId)
            }

            is ActorDetailEvent.OnFilterSelected -> {
                mutableState.update { it.copy(selectedFilter = event.filter) }
            }

            ActorDetailEvent.OnRetry -> {
                val id = state.value.actorId
                if (id > 0) {
                    mutableState.update { it.copy(isLoading = true, error = null) }
                    loadActor(id)
                }
            }
        }
    }

    private fun loadActor(actorId: Int) {
        screenModelScope.launch {
            getActorDetailUseCase(actorId).fold(
                onSuccess = { actor ->
                    mutableState.update { state ->
                        state.copy(
                            isLoading = false,
                            name = actor.name.ifBlank { state.name },
                            profileUrl = actor.profileUrl ?: state.profileUrl,
                            detail = actor,
                            error = null
                        )
                    }
                },
                onFailure = { err ->
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            error = err.message ?: "Unknown error"
                        )
                    }
                }
            )
        }
    }
}
