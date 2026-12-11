package dev.sander212.omnimedia.features.library.presentation

import dev.sander212.omnimedia.core.ui.components.OmniBackButton

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.TurnedInNot
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.components.OmniLibraryListsSkeleton
import dev.sander212.omnimedia.features.library.presentation.components.LibraryGlobalSearchResultsList
import dev.sander212.omnimedia.features.library.presentation.components.LibrarySearchBar
import dev.sander212.omnimedia.features.library.presentation.list.LibraryListDetailsScreen
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.library_list_dropped
import omnimedia.shared.generated.resources.library_list_favorites
import omnimedia.shared.generated.resources.library_list_plan_to_watch
import omnimedia.shared.generated.resources.library_list_watched
import omnimedia.shared.generated.resources.library_search_hint
import omnimedia.shared.generated.resources.user_profile_library
import org.jetbrains.compose.resources.stringResource

data class UserLibraryScreen(
    val userId: String,
    val username: String = "",
    val initialCategoryIndex: Int = 0
) : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<LibraryScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(userId, initialCategoryIndex) {
            screenModel.loadForUser(userId = userId, initialCategoryIndex = initialCategoryIndex)
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val onBgColor = MaterialTheme.colorScheme.onBackground
        val secondaryText = if (isDark) Color(0xFF9E9EA8) else Color(0xFF666666)

        val currentMediaType = when (state.selectedCategoryIndex) {
            0 -> MediaType.MOVIE
            1 -> MediaType.SERIAL
            2 -> MediaType.ANIME
            else -> MediaType.MOVIE
        }

        val libraryLists = listOf(
            LibraryListUiModel(
                LibraryListType.FAVORITES,
                Res.string.library_list_favorites,
                state.favoritesCount,
                Icons.Default.Favorite,
                Color(0xFF5C6BC0)
            ),
            LibraryListUiModel(
                LibraryListType.PLAN_TO_WATCH,
                Res.string.library_list_plan_to_watch,
                state.planToWatchCount,
                Icons.Default.TurnedInNot,
                if (isDark) Color.White else Color.Black
            ),
            LibraryListUiModel(
                LibraryListType.WATCHED,
                Res.string.library_list_watched,
                state.watchedCount,
                Icons.Default.CheckCircle,
                Color(0xFF43A047)
            ),
            LibraryListUiModel(
                LibraryListType.DROPPED,
                Res.string.library_list_dropped,
                state.droppedCount,
                Icons.Outlined.Cancel,
                Color(0xFFE53935)
            )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OmniBackButton(onClick = { navigator.pop() })
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(Res.string.user_profile_library),
                        color = onBgColor,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (username.isNotBlank()) {
                        Text(
                            text = username,
                            color = secondaryText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            LibraryCategoryTabs(
                selectedIndex = state.selectedCategoryIndex,
                onSelect = { screenModel.onEvent(LibraryEvent.OnCategorySelected(it)) },
                isDark = isDark
            )

            Spacer(modifier = Modifier.height(16.dp))

            LibrarySearchBar(
                query = state.searchQuery,
                placeholder = stringResource(Res.string.library_search_hint),
                onQueryChange = { screenModel.onEvent(LibraryEvent.OnSearchQueryChanged(it)) }
            )

            Spacer(modifier = Modifier.height(20.dp))

            if (state.isLoading) {
                OmniLibraryListsSkeleton()
            } else if (state.searchQuery.isNotBlank()) {
                LibraryGlobalSearchResultsList(
                    results = state.searchResults,
                    query = state.searchQuery,
                    isDark = isDark,
                    onClearQuery = { screenModel.onEvent(LibraryEvent.OnSearchQueryChanged("")) },
                    onItemClick = { preview -> navigator.push(MediaDetailScreen(preview)) }
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(libraryLists) { listModel ->
                        LibraryListCard(
                            model = listModel,
                            isDark = isDark,
                            onClick = {
                                navigator.push(
                                    LibraryListDetailsScreen(
                                        listType = listModel.type,
                                        mediaType = currentMediaType,
                                        userId = userId
                                    )
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}
