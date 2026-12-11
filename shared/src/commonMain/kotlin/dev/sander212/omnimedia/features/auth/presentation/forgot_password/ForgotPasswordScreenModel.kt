package dev.sander212.omnimedia.features.auth.presentation.forgot_password

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.auth.domain.usecase.SendPasswordResetEmailUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ForgotPasswordScreenModel(
    private val sendPasswordResetEmailUseCase: SendPasswordResetEmailUseCase
) : StateScreenModel<ForgotPasswordState>(ForgotPasswordState()) {

    fun onEvent(event: ForgotPasswordEvent) {
        when (event) {
            is ForgotPasswordEvent.OnEmailChanged -> mutableState.update { it.copy(email = event.email) }
            ForgotPasswordEvent.OnClearError -> mutableState.update { it.copy(error = null) }
            ForgotPasswordEvent.OnSubmitClicked -> {
                if (state.value.isLoading) return
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, error = null) }

                    sendPasswordResetEmailUseCase(state.value.email.trim()).fold(
                        onSuccess = {
                            mutableState.update { it.copy(isLoading = false, isSuccess = true) }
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