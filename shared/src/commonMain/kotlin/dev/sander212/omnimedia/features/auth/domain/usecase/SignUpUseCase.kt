package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository

class SignUpUseCase(
    private val authRepository: AuthRepository
) {
    private val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]+$".toRegex()

    suspend operator fun invoke(email: String, password: String, completePassword: String): Result<Unit> {
        // Валідація Email
        if (!email.matches(emailRegex)) {
            return Result.failure(IllegalArgumentException("Invalid email format"))
        }

        // Валідація збігу паролів
        if (password != completePassword) {
            return Result.failure(IllegalArgumentException("Passwords do not match"))
        }

        // Валідація пароля
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
        }
        if (!password.first().isUpperCase()) {
            return Result.failure(IllegalArgumentException("Password must start with an uppercase letter"))
        }
        if (!password.any { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Password must contain at least one digit"))
        }

        // Реєстрація та відправка листа
        return authRepository.signUpWithEmail(email, password).onSuccess {
            authRepository.sendEmailVerification()
        }
    }
}