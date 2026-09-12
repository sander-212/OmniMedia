package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository

class CheckEmailVerificationUseCase(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(): Result<Boolean> {
        return authRepository.checkEmailVerified()
    }
}