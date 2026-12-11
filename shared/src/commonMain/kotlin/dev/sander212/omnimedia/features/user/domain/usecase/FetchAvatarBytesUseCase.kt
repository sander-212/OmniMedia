package dev.sander212.omnimedia.features.user.domain.usecase

import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class FetchAvatarBytesUseCase(private val repository: UserRepository) {
    suspend operator fun invoke(url: String): Result<ByteArray> {
        return repository.fetchAvatarBytes(url)
    }
}
