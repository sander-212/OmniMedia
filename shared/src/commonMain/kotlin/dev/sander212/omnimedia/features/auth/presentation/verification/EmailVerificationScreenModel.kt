package dev.sander212.omnimedia.features.auth.presentation.verification

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.auth.domain.usecase.CheckEmailVerificationUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class EmailVerificationScreenModel(
    private val checkEmailVerificationUseCase: CheckEmailVerificationUseCase,
    private val authRepository: AuthRepository,
    private val signOutUseCase: SignOutUseCase
) : StateScreenModel<EmailVerificationState>(
    EmailVerificationState(userEmail = Firebase.auth.currentUser?.email.orEmpty())
) {
    private var cooldownJob: Job? = null

    fun onEvent(event: EmailVerificationEvent) {
        when (event) {
            EmailVerificationEvent.OnCheckVerificationClicked -> {
                if (state.value.isLoading) return
                screenModelScope.launch {
                    mutableState.update {
                        it.copy(
                            isLoading = true,
                            notVerifiedYet = false,
                            resendSuccess = false,
                            error = null
                        )
                    }
                    checkEmailVerificationUseCase().fold(
                        onSuccess = { isVerified ->
                            mutableState.update {
                                it.copy(
                                    isLoading = false,
                                    isVerified = isVerified,
                                    notVerifiedYet = !isVerified
                                )
                            }
                        },
                        onFailure = { error ->
                            mutableState.update {
                                it.copy(
                                    isLoading = false,
                                    error = error.message ?: "Network error"
                                )
                            }
                        }
                    )
                }
            }

            EmailVerificationEvent.OnResendEmailClicked -> {
                if (state.value.isLoading || state.value.resendCooldownSeconds > 0) return
                screenModelScope.launch {
                    mutableState.update {
                        it.copy(
                            isLoading = true,
                            notVerifiedYet = false,
                            resendSuccess = false,
                            error = null
                        )
                    }
                    authRepository.sendEmailVerification().fold(
                        onSuccess = {
                            mutableState.update {
                                it.copy(
                                    isLoading = false,
                                    resendSuccess = true
                                )
                            }
                            startResendCooldown()
                        },
                        onFailure = { error ->
                            mutableState.update {
                                it.copy(
                                    isLoading = false,
                                    error = error.message ?: "Network error"
                                )
                            }
                        }
                    )
                }
            }

            EmailVerificationEvent.OnSignOutClicked -> {
                if (state.value.isLoading) return
                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, error = null) }
                    runCatching { signOutUseCase() }
                    mutableState.update { it.copy(isLoading = false, isSignedOut = true) }
                }
            }
        }
    }

    private fun startResendCooldown() {
        cooldownJob?.cancel()
        cooldownJob = screenModelScope.launch {
            for (remaining in 60 downTo 1) {
                mutableState.update { it.copy(resendCooldownSeconds = remaining) }
                delay(1_000L)
            }
            mutableState.update { it.copy(resendCooldownSeconds = 0) }
        }
    }
}
