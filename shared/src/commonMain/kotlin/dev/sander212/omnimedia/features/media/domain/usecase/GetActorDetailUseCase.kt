package dev.sander212.omnimedia.features.media.domain.usecase

import dev.sander212.omnimedia.features.media.domain.model.ActorDetail
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository

class GetActorDetailUseCase(
    private val repository: MediaRepository
) {
    suspend operator fun invoke(actorId: Int): Result<ActorDetail> {
        return repository.getActorDetail(actorId)
    }
}
