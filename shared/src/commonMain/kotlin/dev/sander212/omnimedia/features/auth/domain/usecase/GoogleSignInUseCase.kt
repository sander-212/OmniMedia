package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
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
                val currentUser = Firebase.auth.currentUser
                val resolvedEmail = email.ifBlank { currentUser?.email.orEmpty() }
                val resolvedName = displayName
                    .takeIf { it.isNotBlank() && it != "User" }
                    ?: currentUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: displayName.ifBlank { "User" }

                var profileResult = userRepository.createUserProfile(
                    uid = uid,
                    username = resolvedName,
                    email = resolvedEmail
                )
                if (profileResult.isFailure) {
                    profileResult = userRepository.createUserProfile(
                        uid = uid,
                        username = resolvedName,
                        email = resolvedEmail
                    )
                }
                if (profileResult.isFailure) {
                    runCatching { authRepository.signOut() }
                }
                profileResult
            },
            onFailure = { error -> Result.failure(error) }
        )
    }
}
