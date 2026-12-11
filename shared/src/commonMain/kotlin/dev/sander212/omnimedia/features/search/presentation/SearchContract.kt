package dev.sander212.omnimedia.features.search.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import org.jetbrains.compose.resources.StringResource

@Immutable
data class SearchFilterState(
    val selectedGenres: Set<Int> = emptySet(),
    val selectedDecades: Set<Int> = emptySet(),
    val exactYear: String = "",
    val selectedCertification: String? = null
)

data class SearchState(
    val query: String = "",
    val selectedCategoryIndex: Int = 0,
    val trendingItems: List<MediaPreview> = emptyList(),
    val randomGenres: List<GenreUiModel> = emptyList(),
    val allGenres: List<GenreUiModel> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val searchResults: List<MediaPreview> = emptyList(),
    val isSearching: Boolean = false,
    val searchError: String? = null,
    val isFilterSheetVisible: Boolean = false,
    val currentPage: Int = 1,
    val isPaginating: Boolean = false,
    val canLoadMore: Boolean = true,
    val filters: SearchFilterState = SearchFilterState(),
    val appliedFilters: SearchFilterState = SearchFilterState()
)

data class GenreUiModel(
    val id: Int,
    val nameRes: StringResource,
    val color: Color
)

sealed interface SearchEvent {
    data class OnQueryChanged(val query: String) : SearchEvent
    data class OnCategorySelected(val index: Int) : SearchEvent
    data object OnRetry : SearchEvent
    data class SetFilterSheetVisibility(val isVisible: Boolean) : SearchEvent
    data class ToggleGenreFilter(val genreId: Int) : SearchEvent
    data class ToggleDecadeFilter(val decade: Int) : SearchEvent
    data class SetExactYearFilter(val year: String) : SearchEvent
    data class SetCertificationFilter(val cert: String?) : SearchEvent
    data object ApplyFilters : SearchEvent
    data object ResetFilters : SearchEvent
    data object LoadNextPage : SearchEvent
}
