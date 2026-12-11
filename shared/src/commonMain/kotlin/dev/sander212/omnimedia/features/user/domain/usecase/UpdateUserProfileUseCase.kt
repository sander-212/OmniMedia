package dev.sander212.omnimedia.features.user.domain.usecase

import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class UpdateUserProfileUseCase(private val repository: UserRepository) {
    suspend operator fun invoke(
        uid: String,
        username: String,
        bio: String,
        avatarUrl: String? = null,
        avatarStoragePath: String? = null,
        favoriteGenres: List<Int> = emptyList()
    ): Result<UserProfile> {
        return repository.updateUserProfile(
            uid = uid,
            username = username,
            bio = bio,
            avatarUrl = avatarUrl,
            avatarStoragePath = avatarStoragePath,
            favoriteGenres = favoriteGenres
        )
    }
}
