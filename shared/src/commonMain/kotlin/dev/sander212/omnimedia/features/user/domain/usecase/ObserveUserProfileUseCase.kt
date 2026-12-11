package dev.sander212.omnimedia.features.user.domain.usecase

import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import kotlinx.coroutines.flow.Flow

class ObserveUserProfileUseCase(private val repository: UserRepository) {
    operator fun invoke(uid: String): Flow<UserProfile?> {
        return repository.observeUserProfile(uid)
    }
}
