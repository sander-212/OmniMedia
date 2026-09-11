package dev.sander212.omnimedia.features.auth.presentation.signup

import cafe.adriel.voyager.core.model.StateScreenModel
import kotlinx.coroutines.flow.update

class SignUpScreenModel : StateScreenModel<SignUpState>(SignUpState()) {

    fun onEvent(event: SignUpEvent) {
        when (event) {
            is SignUpEvent.OnUsernameChanged -> mutableState.update { it.copy(username = event.username) }
            is SignUpEvent.OnEmailChanged -> mutableState.update { it.copy(email = event.email) }
            is SignUpEvent.OnPasswordChanged -> mutableState.update { it.copy(password = event.password) }
            is SignUpEvent.OnCompletePasswordChanged -> mutableState.update { it.copy(completePassword = event.password) }
            SignUpEvent.OnTogglePasswordVisibility -> mutableState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            SignUpEvent.OnToggleCompletePasswordVisibility -> mutableState.update { it.copy(isCompletePasswordVisible = !it.isCompletePasswordVisible) }
            SignUpEvent.OnSignUpClicked -> {
            }
            SignUpEvent.OnSignInClicked -> {
            }
        }
    }
}