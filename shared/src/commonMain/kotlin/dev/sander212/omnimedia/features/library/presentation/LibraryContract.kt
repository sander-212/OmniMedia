package dev.sander212.omnimedia.features.library.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import org.jetbrains.compose.resources.StringResource

@Immutable
data class LibrarySearchResultItem(
    val preview: MediaPreview,
    val listType: LibraryListType
)

@Immutable
data class LibraryState(
    val isLoading: Boolean = true,
    val selectedCategoryIndex: Int = 0,
    val favoritesCount: Int = 0,
    val planToWatchCount: Int = 0,
    val watchedCount: Int = 0,
    val droppedCount: Int = 0,
    val searchQuery: String = "",
    val searchResults: List<LibrarySearchResultItem> = emptyList()
)

sealed interface LibraryEvent {
    data class OnCategorySelected(val index: Int) : LibraryEvent
    data class OnSearchQueryChanged(val query: String) : LibraryEvent
}

enum class LibraryListType {
    FAVORITES, PLAN_TO_WATCH, WATCHED, DROPPED
}

data class LibraryListUiModel(
    val type: LibraryListType,
    val titleRes: StringResource,
    val count: Int,
    val icon: ImageVector,
    val iconTint: Color
)
