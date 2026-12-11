package dev.sander212.omnimedia.features.media.presentation.actor

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.media.domain.model.ActorCredit
import dev.sander212.omnimedia.features.media.domain.model.ActorDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaType

enum class ActorMediaFilter {
    ALL,
    MOVIES,
    SERIES,
    ANIME
}

@Immutable
data class ActorDetailState(
    val isLoading: Boolean = true,
    val actorId: Int = 0,
    val name: String = "",
    val profileUrl: String? = null,
    val detail: ActorDetail? = null,
    val selectedFilter: ActorMediaFilter = ActorMediaFilter.ALL,
    val error: String? = null
) {
    val allCredits: List<ActorCredit>
        get() = detail?.credits.orEmpty()

    val moviesCount: Int
        get() = allCredits.count { it.media.mediaType == MediaType.MOVIE }

    val seriesCount: Int
        get() = allCredits.count { it.media.mediaType == MediaType.SERIAL }

    val animeCount: Int
        get() = allCredits.count { it.media.mediaType == MediaType.ANIME }

    val filteredCredits: List<ActorCredit>
        get() = when (selectedFilter) {
            ActorMediaFilter.ALL -> allCredits
            ActorMediaFilter.MOVIES -> allCredits.filter { it.media.mediaType == MediaType.MOVIE }
            ActorMediaFilter.SERIES -> allCredits.filter { it.media.mediaType == MediaType.SERIAL }
            ActorMediaFilter.ANIME -> allCredits.filter { it.media.mediaType == MediaType.ANIME }
        }
}

sealed interface ActorDetailEvent {
    data class OnInit(
        val actorId: Int,
        val initialName: String,
        val initialImageUrl: String?
    ) : ActorDetailEvent

    data class OnFilterSelected(val filter: ActorMediaFilter) : ActorDetailEvent
    data object OnRetry : ActorDetailEvent
}
