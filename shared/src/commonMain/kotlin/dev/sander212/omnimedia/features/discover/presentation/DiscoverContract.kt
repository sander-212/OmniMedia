package dev.sander212.omnimedia.features.discover.presentation

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverCardItem
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverRatingSource
import dev.sander212.omnimedia.features.search.presentation.GenreUiModel
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.StringResource

enum class DiscoverStage {
    SETUP,
    SWIPING,
    MATCHED
}

@Immutable
data class DiscoverState(
    val stage: DiscoverStage = DiscoverStage.SETUP,
    val categoryIndex: Int = 0, // 0 = All, 1 = Movies, 2 = Series, 3 = Anime
    val availableGenres: List<GenreUiModel> = emptyList(),
    val selectedGenres: Set<Int> = emptySet(),
    val profileFavoriteGenres: List<Int> = emptyList(),
    val selectedDecades: Set<Int> = emptySet(),
    val exactYear: String = "",
    val ratingSource: DiscoverRatingSource = DiscoverRatingSource.TMDB,
    val minRating: Double = 0.0,
    val excludeLibraryItems: Boolean = true,
    val deck: List<DiscoverCardItem> = emptyList(),
    val currentIndex: Int = 0,
    val likedItems: List<DiscoverCardItem> = emptyList(),
    val targetLikesCount: Int = 3,
    val isLoadingDeck: Boolean = false,
    val isLoadingMore: Boolean = false,
    val hasReachedEnd: Boolean = false,
    val error: String? = null,
    val highlightedWinnerKey: String? = null,
    val surpriseScrollNonce: Int = 0,
    val addedToPlanKeys: Set<String> = emptySet(),
    val addingToPlanKeys: Set<String> = emptySet()
) {
    val currentCard: DiscoverCardItem?
        get() = deck.getOrNull(currentIndex)

    val nextCard: DiscoverCardItem?
        get() = deck.getOrNull(currentIndex + 1)

    val hasActiveFilters: Boolean
        get() = categoryIndex != 0 ||
                selectedGenres.isNotEmpty() ||
                selectedDecades.isNotEmpty() ||
                exactYear.isNotEmpty() ||
                ratingSource != DiscoverRatingSource.TMDB ||
                minRating > 0.0 ||
                !excludeLibraryItems
}

sealed interface DiscoverEvent {
    data class OnCategorySelected(val index: Int) : DiscoverEvent
    data class OnToggleGenre(val genreId: Int) : DiscoverEvent
    data object OnApplyProfileGenres : DiscoverEvent
    data class OnToggleDecade(val decade: Int) : DiscoverEvent
    data class OnExactYearChanged(val year: String) : DiscoverEvent
    data class OnRatingSourceSelected(val source: DiscoverRatingSource) : DiscoverEvent
    data class OnMinRatingSelected(val rating: Double) : DiscoverEvent
    data class OnToggleExcludeLibrary(val exclude: Boolean) : DiscoverEvent
    data object OnResetFilters : DiscoverEvent

    data object OnStartSwiping : DiscoverEvent
    data object OnBackToSetup : DiscoverEvent
    data object OnSwipeAgain : DiscoverEvent
    data object OnRetryLoading : DiscoverEvent
    data object OnShowPartialMatches : DiscoverEvent

    data object OnSwipeRight : DiscoverEvent
    data object OnSwipeLeft : DiscoverEvent

    data object OnSurpriseMeClicked : DiscoverEvent
    data class OnAddToPlanToWatch(val item: DiscoverCardItem) : DiscoverEvent
}

fun resolveGenreNameRes(genreId: Int): StringResource? {
    return when (genreId) {
        28, 10759 -> Res.string.genre_action
        12 -> Res.string.genre_adventure
        16 -> Res.string.genre_animation
        35 -> Res.string.genre_comedy
        80 -> Res.string.genre_crime
        99 -> Res.string.genre_documentary
        18 -> Res.string.genre_drama
        10751 -> Res.string.genre_family
        14 -> Res.string.genre_fantasy
        36 -> Res.string.genre_history
        27 -> Res.string.genre_horror
        10402 -> Res.string.genre_music
        9648 -> Res.string.genre_mystery
        10749 -> Res.string.genre_romance
        878, 10765 -> Res.string.genre_scifi
        53 -> Res.string.genre_thriller
        10752, 10768 -> Res.string.genre_war
        37 -> Res.string.genre_western
        10762 -> Res.string.genre_kids
        10764 -> Res.string.genre_reality
        10767 -> Res.string.genre_talk
        else -> null
    }
}
