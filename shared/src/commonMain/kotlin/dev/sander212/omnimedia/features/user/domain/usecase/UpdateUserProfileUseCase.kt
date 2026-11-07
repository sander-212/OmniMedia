package dev.sander212.omnimedia.features.user.domain.usecase

import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class UpdateUserProfileUseCase(private val repository: UserRepository) {
    suspend operator fun invoke(
        uid: String,
        username: String,
        bio: String,
        avatarUrl: String? = null,
        favoriteGenres: List<Int> = emptyList()
    ): Result<Unit> {
        return repository.updateUserProfile(uid, username, bio, avatarUrl, favoriteGenres)
    }
}
