package dev.sander212.omnimedia.features.user.domain.usecase

import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class GetCachedUserProfileUseCase(private val repository: UserRepository) {
    operator fun invoke(uid: String): UserProfile? {
        return repository.getCachedUserProfile(uid)
    }
}
