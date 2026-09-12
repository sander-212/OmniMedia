package dev.sander212.omnimedia.features.home.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class HomeScreenModel(
    private val signOutUseCase: SignOutUseCase
) : StateScreenModel<HomeState>(HomeState()) {

    fun onEvent(event: HomeEvent) {
        when (event) {
            HomeEvent.OnSignOutClicked -> {
                screenModelScope.launch {
                    signOutUseCase()
                    mutableState.update { it.copy(isLoggedOut = true) }
                }
            }
        }
    }
}