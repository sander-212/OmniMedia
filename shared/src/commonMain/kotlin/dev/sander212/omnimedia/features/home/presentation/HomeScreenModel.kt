package dev.sander212.omnimedia.features.home.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetHomeMediaUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeScreenModel(
    private val signOutUseCase: SignOutUseCase,
    private val getHomeMediaUseCase: GetHomeMediaUseCase
) : StateScreenModel<HomeState>(HomeState()) {

    init {
        loadData()
    }

    private fun loadData() {
        screenModelScope.launch {
            mutableState.update { it.copy(isLoading = true, error = null) }

            getHomeMediaUseCase().fold(
                onSuccess = { result ->
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            movies = result.movies,
                            serials = result.serials,
                            anime = result.anime
                        )
                    }
                },
                onFailure = { error ->
                    mutableState.update { it.copy(isLoading = false, error = error.message) }
                }
            )
        }
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.OnSignOutClicked -> {
                screenModelScope.launch {
                    signOutUseCase()
                    mutableState.update { it.copy(isLoggedOut = true) }
                }
            }
            HomeEvent.OnRetryClicked -> loadData()
        }
    }
}