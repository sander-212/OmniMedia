package dev.sander212.omnimedia.features.search.presentation

import androidx.compose.ui.graphics.Color
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import org.jetbrains.compose.resources.StringResource

data class SearchState(
    val query: String = "",
    val selectedCategoryIndex: Int = 0,
    val trendingItems: List<MediaPreview> = emptyList(),
    val randomGenres: List<GenreUiModel> = emptyList(),
    val isLoading: Boolean = true,
    val error: String? = null,
    val searchResults: List<MediaPreview> = emptyList(),
    val isSearching: Boolean = false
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
}