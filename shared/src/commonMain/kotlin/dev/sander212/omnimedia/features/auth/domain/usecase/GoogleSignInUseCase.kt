package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class GoogleSignInUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository
) {
    suspend operator fun invoke(
        idToken: String,
        accessToken: String? = null,
        email: String,
        displayName: String
    ): Result<Unit> {
        return authRepository.signInWithGoogle(idToken, accessToken).fold(
            onSuccess = { uid ->
                userRepository.createUserProfile(
                    uid = uid,
                    username = displayName,
                    email = email
                )
            },
            onFailure = { error -> Result.failure(error) }
        )
    }
}