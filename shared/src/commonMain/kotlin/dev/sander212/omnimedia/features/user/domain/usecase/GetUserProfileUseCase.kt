package dev.sander212.omnimedia.features.user.domain.usecase

import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class GetUserProfileUseCase(private val repository: UserRepository) {
    suspend operator fun invoke(uid: String, forceRefresh: Boolean = false): Result<UserProfile> {
        return repository.getUserProfile(uid, forceRefresh)
    }
}
