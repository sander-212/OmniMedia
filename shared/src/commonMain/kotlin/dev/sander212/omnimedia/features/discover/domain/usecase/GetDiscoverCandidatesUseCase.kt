package dev.sander212.omnimedia.features.discover.domain.usecase

import dev.sander212.omnimedia.features.discover.domain.model.DiscoverCardItem
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverFilters
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository

class GetDiscoverCandidatesUseCase(
    private val mediaRepository: MediaRepository
) {
    suspend operator fun invoke(
        filters: DiscoverFilters,
        page: Int,
        omniRatingsMap: Map<String, String>
    ): Result<List<DiscoverCardItem>> {
        return mediaRepository.getDiscoverCandidates(
            filters = filters,
            page = page,
            omniRatingsMap = omniRatingsMap
        )
    }
}
