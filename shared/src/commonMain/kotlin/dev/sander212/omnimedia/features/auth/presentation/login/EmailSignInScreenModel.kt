package dev.sander212.omnimedia.features.auth.presentation.login

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.auth.domain.usecase.SignInUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EmailSignInScreenModel(
    private val signInUseCase: SignInUseCase
) : StateScreenModel<EmailSignInState>(EmailSignInState()) {

    fun onEvent(event: EmailSignInEvent) {
        when (event) {
            is EmailSignInEvent.OnEmailChanged -> mutableState.update { it.copy(email = event.email) }
            is EmailSignInEvent.OnPasswordChanged -> mutableState.update { it.copy(password = event.password) }
            EmailSignInEvent.OnTogglePasswordVisibility -> mutableState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            EmailSignInEvent.OnClearError -> mutableState.update { it.copy(error = null) }

            EmailSignInEvent.OnSignInClicked -> {
                if (state.value.isLoading) return
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, error = null) }

                    signInUseCase(state.value.email.trim(), state.value.password).fold(
                        onSuccess = {
                            mutableState.update { it.copy(isLoading = false, isSignInSuccessful = true) }
                        },
                        onFailure = { error ->
                            mutableState.update { it.copy(isLoading = false, error = error.message) }
                        }
                    )
                }
            }
            EmailSignInEvent.OnSignUpClicked -> {}
            EmailSignInEvent.OnForgotPasswordClicked -> {}
        }
    }
}