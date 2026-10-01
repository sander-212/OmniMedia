package dev.sander212.omnimedia.features.user.domain.usecase

import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class UploadAvatarUseCase(private val repository: UserRepository) {
    suspend operator fun invoke(uid: String, imageBytes: ByteArray): Result<String> {
        return repository.uploadAvatar(uid, imageBytes)
    }
}