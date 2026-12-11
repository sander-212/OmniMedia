package dev.sander212.omnimedia.features.media.domain.repository

import dev.sander212.omnimedia.features.discover.domain.model.DiscoverCardItem
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverFilters
import dev.sander212.omnimedia.features.media.domain.model.ActorDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.domain.model.SearchFilters

interface MediaRepository {
    fun prefetchHomeAndSearch()
    suspend fun getTrendingMovies(): Result<List<MediaPreview>>
    suspend fun getTrendingSerials(): Result<List<MediaPreview>>
    suspend fun getAnime(): Result<List<MediaPreview>>
    suspend fun getMediaDetails(id: Int, isMovie: Boolean): Result<MediaDetail>
    suspend fun getActorDetail(actorId: Int): Result<ActorDetail>
    suspend fun getMediaList(type: MediaType, page: Int): Result<List<MediaPreview>>
    suspend fun getTrendingAll(): Result<List<MediaPreview>>
    suspend fun getMediaByGenre(genreId: Int, page: Int): Result<List<MediaPreview>>
    suspend fun searchMedia(query: String, categoryIndex: Int, page: Int = 1, filters: SearchFilters? = null): Result<List<MediaPreview>>
    suspend fun getDiscoverCandidates(
        filters: DiscoverFilters,
        page: Int,
        omniRatingsMap: Map<String, String>
    ): Result<List<DiscoverCardItem>>
}