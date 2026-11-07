package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository

class ChangePasswordUseCase(
    private val authRepository: AuthRepository
) {
    suspend operator fun invoke(
        currentPassword: String,
        newPassword: String,
        confirmNewPassword: String
    ): Result<Unit> {
        if (currentPassword.isBlank() || newPassword.isBlank() || confirmNewPassword.isBlank()) {
            return Result.failure(IllegalArgumentException("Fields cannot be empty"))
        }
        if (newPassword != confirmNewPassword) {
            return Result.failure(IllegalArgumentException("Passwords do not match"))
        }
        if (newPassword.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
        }
        if (!newPassword.first().isUpperCase()) {
            return Result.failure(IllegalArgumentException("Password must start with an uppercase letter"))
        }
        if (!newPassword.any { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Password must contain at least one digit"))
        }
        if (currentPassword == newPassword) {
            return Result.failure(IllegalArgumentException("New password must be different"))
        }

        return authRepository.changePassword(currentPassword, newPassword)
    }
}
