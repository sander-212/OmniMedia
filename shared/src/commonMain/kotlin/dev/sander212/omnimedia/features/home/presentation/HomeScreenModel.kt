package dev.sander212.omnimedia.features.home.presentation

import cafe.adriel.voyager.core.model.ScreenModelStore
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import dev.sander212.omnimedia.features.media.domain.usecase.GetHomeMediaUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeScreenModel(
    private val getHomeMediaUseCase: GetHomeMediaUseCase
) : StateScreenModel<HomeState>(HomeState()) {

    private var loadJob: Job? = null
    private val childTabScreens = linkedMapOf<String, Screen>()

    init {
        loadData()
    }

    fun registerChildTabScreens(screens: List<Screen>) {
        screens.forEach { screen ->
            childTabScreens[screen.key] = screen
        }
    }

    private fun loadData() {
        loadJob?.cancel()
        loadJob = screenModelScope.launch {
            mutableState.update { it.copy(isLoading = true, error = null) }

            getHomeMediaUseCase().fold(
                onSuccess = { result ->
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            movies = result.movies,
                            serials = result.serials,
                            anime = result.anime,
                            error = null
                        )
                    }
                },
                onFailure = { error ->
                    mutableState.update {
                        it.copy(
                            isLoading = false,
                            error = error.message?.takeIf { msg -> msg.isNotBlank() } ?: "Network error"
                        )
                    }
                }
            )
        }
    }

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.OnRetryClicked -> loadData()
        }
    }

    override fun onDispose() {
        loadJob?.cancel()
        childTabScreens.values.forEach { tabScreen ->
            ScreenModelStore.onDispose(tabScreen)
        }
        childTabScreens.clear()
        super.onDispose()
    }
}
