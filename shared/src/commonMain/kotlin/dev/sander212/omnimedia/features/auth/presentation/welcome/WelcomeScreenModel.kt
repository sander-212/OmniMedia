package dev.sander212.omnimedia.features.auth.presentation.welcome

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.auth.domain.usecase.GoogleSignInUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WelcomeScreenModel(
    private val googleSignInUseCase: GoogleSignInUseCase
) : StateScreenModel<WelcomeState>(WelcomeState()) {

    fun onEvent(event: WelcomeEvent) {
        when (event) {
            WelcomeEvent.OnClearError -> mutableState.update { it.copy(error = null) }
            is WelcomeEvent.OnGoogleAuthError -> mutableState.update { it.copy(error = event.message) }
            is WelcomeEvent.OnGoogleAuthResult -> {
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, error = null) }

                    googleSignInUseCase(
                        idToken = event.idToken,
                        accessToken = event.accessToken,
                        email = event.email,
                        displayName = event.displayName
                    ).fold(
                        onSuccess = {
                            mutableState.update { it.copy(isLoading = false, isGoogleAuthSuccessful = true) }
                        },
                        onFailure = { error ->
                            mutableState.update { it.copy(isLoading = false, error = error.message) }
                        }
                    )
                }
            }
        }
    }
}