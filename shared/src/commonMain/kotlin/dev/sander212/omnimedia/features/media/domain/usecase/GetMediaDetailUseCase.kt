package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository

class GetMediaDetailUseCase(
    private val repository: MediaRepository
) {
    suspend operator fun invoke(id: Int, isMovie: Boolean): Result<MediaDetail> {
        return repository.getMediaDetails(id, isMovie)
    }
}