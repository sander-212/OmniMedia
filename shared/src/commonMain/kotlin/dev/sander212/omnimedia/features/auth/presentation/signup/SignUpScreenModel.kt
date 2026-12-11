package dev.sander212.omnimedia.features.auth.presentation.signup

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.auth.domain.usecase.SignUpUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class SignUpScreenModel(
    private val signUpUseCase: SignUpUseCase
) : StateScreenModel<SignUpState>(SignUpState()) {

    fun onEvent(event: SignUpEvent) {
        when (event) {
            is SignUpEvent.OnUsernameChanged -> mutableState.update { it.copy(username = event.username) }
            is SignUpEvent.OnEmailChanged -> mutableState.update { it.copy(email = event.email) }
            is SignUpEvent.OnPasswordChanged -> mutableState.update { it.copy(password = event.password) }
            is SignUpEvent.OnCompletePasswordChanged -> mutableState.update { it.copy(completePassword = event.password) }
            SignUpEvent.OnTogglePasswordVisibility -> mutableState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            SignUpEvent.OnToggleCompletePasswordVisibility -> mutableState.update { it.copy(isCompletePasswordVisible = !it.isCompletePasswordVisible) }
            SignUpEvent.OnClearError -> mutableState.update { it.copy(error = null) }
            SignUpEvent.OnNavigationHandled -> mutableState.update { it.copy(isSignUpSuccessful = false) }

            SignUpEvent.OnSignUpClicked -> {
                if (state.value.isLoading) return
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, error = null) }

                    val result = signUpUseCase(
                        username = state.value.username.trim(),
                        email = state.value.email.trim(),
                        password = state.value.password,
                        completePassword = state.value.completePassword
                    )

                    result.fold(
                        onSuccess = {
                            mutableState.update { it.copy(isLoading = false, isSignUpSuccessful = true) }
                        },
                        onFailure = { error ->
                            mutableState.update {
                                it.copy(
                                    isLoading = false,
                                    error = error.message ?: "Unknown error"
                                )
                            }
                        }
                    )
                }
            }
            SignUpEvent.OnSignInClicked -> {
            }
        }
    }
}