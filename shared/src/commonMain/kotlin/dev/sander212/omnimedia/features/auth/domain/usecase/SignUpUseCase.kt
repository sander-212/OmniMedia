package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class SignUpUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) {
    private val emailRegex = "^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]+$".toRegex()

    suspend operator fun invoke(
        username: String,
        email: String,
        password: String,
        completePassword: String
    ): Result<Unit> {
        if (username.isBlank()) {
            return Result.failure(IllegalArgumentException("Fields cannot be empty"))
        }
        if (!email.matches(emailRegex)) {
            return Result.failure(IllegalArgumentException("Invalid email format"))
        }
        if (password != completePassword) {
            return Result.failure(IllegalArgumentException("Passwords do not match"))
        }
        if (password.length < 6) {
            return Result.failure(IllegalArgumentException("Password must be at least 6 characters"))
        }
        if (!password.first().isUpperCase()) {
            return Result.failure(IllegalArgumentException("Password must start with an uppercase letter"))
        }
        if (!password.any { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("Password must contain at least one digit"))
        }

        return authRepository.signUpWithEmail(email, password).fold(
            onSuccess = { uid ->
                var profileResult = userRepository.createUserProfile(uid, username, email)
                if (profileResult.isFailure) {
                    profileResult = userRepository.createUserProfile(uid, username, email)
                }
                profileResult.fold(
                    onSuccess = {
                        val verifyResult = authRepository.sendEmailVerification()
                        if (verifyResult.isFailure) {
                            runCatching { authRepository.sendEmailVerification() }
                        }
                        Result.success(Unit)
                    },
                    onFailure = { error ->
                        // Roll back freshly created Auth user so we never strand an account without a profile.
                        val deleted = runCatching { authRepository.deleteCurrentUser() }.getOrNull()
                        if (deleted == null || deleted.isFailure) {
                            runCatching { authRepository.signOut() }
                        }
                        Result.failure(error)
                    }
                )
            },
            onFailure = { error -> Result.failure(error) }
        )
    }
}