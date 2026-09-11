package dev.sander212.omnimedia.features.auth.presentation.login

import cafe.adriel.voyager.core.model.StateScreenModel
import kotlinx.coroutines.flow.update

class EmailSignInScreenModel : StateScreenModel<EmailSignInState>(EmailSignInState()) {

    fun onEvent(event: EmailSignInEvent) {
        when (event) {
            is EmailSignInEvent.OnEmailChanged -> {
                mutableState.update { it.copy(email = event.email) }
            }
            is EmailSignInEvent.OnPasswordChanged -> {
                mutableState.update { it.copy(password = event.password) }
            }
            EmailSignInEvent.OnTogglePasswordVisibility -> {
                mutableState.update { it.copy(isPasswordVisible = !it.isPasswordVisible) }
            }
            EmailSignInEvent.OnSignInClicked -> {
                // TODO: Вызов UseCase для Firebase авторизации
                // screenModelScope.launch { ... }
            }
            EmailSignInEvent.OnSignUpClicked -> {
                // Логика перехода или аналитики
            }
            EmailSignInEvent.OnForgotPasswordClicked -> {
                // Логика восстановления пароля
            }
        }
    }
}