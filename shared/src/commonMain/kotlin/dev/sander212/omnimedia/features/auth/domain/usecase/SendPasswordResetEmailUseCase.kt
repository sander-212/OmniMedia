package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository

class SendPasswordResetEmailUseCase(
    private val authRepository: AuthRepository
) {
    private val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]+$".toRegex()

    suspend operator fun invoke(email: String): Result<Unit> {
        if (email.isBlank()) {
            return Result.failure(IllegalArgumentException("Fields cannot be empty"))
        }
        if (!email.matches(emailRegex)) {
            return Result.failure(IllegalArgumentException("Invalid email format"))
        }
        return authRepository.sendPasswordResetEmail(email)
    }
}