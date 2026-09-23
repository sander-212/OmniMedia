package dev.sander212.omnimedia.features.library.presentation

import androidx.compose.runtime.Immutable
import org.jetbrains.compose.resources.StringResource
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector

@Immutable
data class LibraryState(
    val selectedCategoryIndex: Int = 0,
    val favoritesCount: Int = 12,
    val planToWatchCount: Int = 48,
    val watchedCount: Int = 156,
    val droppedCount: Int = 7
)

sealed interface LibraryEvent {
    data class OnCategorySelected(val index: Int) : LibraryEvent
    data class OnListClicked(val listType: LibraryListType) : LibraryEvent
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