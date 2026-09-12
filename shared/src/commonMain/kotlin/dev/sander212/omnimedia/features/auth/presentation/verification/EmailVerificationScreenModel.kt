package dev.sander212.omnimedia.features.auth.presentation.verification

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.auth.domain.usecase.CheckEmailVerificationUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EmailVerificationScreenModel(
    private val checkEmailVerificationUseCase: CheckEmailVerificationUseCase,
    private val authRepository: AuthRepository
) : StateScreenModel<EmailVerificationState>(EmailVerificationState()) {

    fun onEvent(event: EmailVerificationEvent) {
        when (event) {
            EmailVerificationEvent.OnCheckVerificationClicked -> {
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, error = null) }
                    checkEmailVerificationUseCase().fold(
                        onSuccess = { isVerified ->
                            mutableState.update { it.copy(isLoading = false, isVerified = isVerified) }
                        },
                        onFailure = { error ->
                            mutableState.update { it.copy(isLoading = false, error = error.message) }
                        }
                    )
                }
            }
            EmailVerificationEvent.OnResendEmailClicked -> {
                screenModelScope.launch {
                    authRepository.sendEmailVerification()
                }
            }
        }
    }
}