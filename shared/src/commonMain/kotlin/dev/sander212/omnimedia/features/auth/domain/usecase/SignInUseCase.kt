package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository

class SignInUseCase(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(email: String, password: String): Result<Unit> {
        if (email.isBlank() || password.isBlank()) {
            return Result.failure(IllegalArgumentException("Fields cannot be empty"))
        }
        return authRepository.signInWithEmail(email, password)
    }
}