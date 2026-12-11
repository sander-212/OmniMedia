package dev.sander212.omnimedia.features.library.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.TurnedInNot
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.components.OmniLibraryListsSkeleton
import dev.sander212.omnimedia.features.importer.presentation.ImportScreen
import dev.sander212.omnimedia.features.library.presentation.components.LibraryGlobalSearchResultsList
import dev.sander212.omnimedia.features.library.presentation.components.LibrarySearchBar
import dev.sander212.omnimedia.features.library.presentation.list.LibraryListDetailsScreen
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import org.jetbrains.compose.resources.stringResource
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

class LibraryScreen(
    private val sessionKey: String = ""
) : Screen {
    override val key: cafe.adriel.voyager.core.screen.ScreenKey
        get() = "tab_library_$sessionKey"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<LibraryScreenModel>()
        val state by screenModel.state.collectAsState()
        LaunchedEffect(Unit) { screenModel.refreshForCurrentUser() }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val onBgColor = MaterialTheme.colorScheme.onBackground

        val currentMediaType = when (state.selectedCategoryIndex) {
            0 -> MediaType.MOVIE
            1 -> MediaType.SERIAL
            2 -> MediaType.ANIME
            else -> MediaType.MOVIE
        }

        val libraryLists = listOf(
            LibraryListUiModel(LibraryListType.FAVORITES, Res.string.library_list_favorites, state.favoritesCount, Icons.Default.Favorite, Color(0xFF5C6BC0)), // Синій
            LibraryListUiModel(LibraryListType.PLAN_TO_WATCH, Res.string.library_list_plan_to_watch, state.planToWatchCount, Icons.Default.TurnedInNot, if (isDark) Color.White else Color.Black),
            LibraryListUiModel(LibraryListType.WATCHED, Res.string.library_list_watched, state.watchedCount, Icons.Default.CheckCircle, Color(0xFF43A047)), // Зелений
            LibraryListUiModel(LibraryListType.DROPPED, Res.string.library_list_dropped, state.droppedCount, Icons.Outlined.Cancel, Color(0xFFE53935)) // Червоний
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .statusBarsPadding()
                .padding(horizontal = 24.dp)
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.library_title),
                    color = onBgColor,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold
                )

                val importAccent = Color(0xFF5A75B3)
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isDark) importAccent.copy(alpha = 0.18f) else importAccent.copy(alpha = 0.12f),
                    border = androidx.compose.foundation.BorderStroke(
                        width = 1.dp,
                        color = importAccent.copy(alpha = if (isDark) 0.45f else 0.35f)
                    ),
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { navigator.push(ImportScreen()) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFF9FB4E8) else importAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = stringResource(Res.string.import_button_short),
                            color = if (isDark) Color.White else Color(0xFF1F2A44),
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.Bold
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
                                navigator.push(LibraryListDetailsScreen(listModel.type, currentMediaType))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryCategoryTabs(selectedIndex: Int, onSelect: (Int) -> Unit, isDark: Boolean) {
    val categories = listOf(Res.string.library_tab_movies, Res.string.library_tab_series, Res.string.library_tab_anime)

    val containerBg = if (isDark) Color(0xFF1E1E1E) else Color(0xFFEEEEEE)
    val selectedBg = MaterialTheme.colorScheme.primary
    val unselectedText = if (isDark) Color.Gray else Color.DarkGray
    val selectedText = MaterialTheme.colorScheme.onPrimary

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .background(containerBg, RoundedCornerShape(24.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        categories.forEachIndexed { index, titleRes ->
            val isSelected = selectedIndex == index
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(20.dp))
                    .background(if (isSelected) selectedBg else Color.Transparent)
                    .clickable { onSelect(index) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(titleRes),
                    color = if (isSelected) selectedText else unselectedText,
                    fontSize = 14.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun LibraryListCard(model: LibraryListUiModel, isDark: Boolean, onClick: () -> Unit) {
    val cardBg = if (isDark) Color(0xFF1E1E1E) else Color.White
    val textColor = if (isDark) Color.White else Color.Black
    val subtitleColor = if (isDark) Color.Gray else Color.DarkGray
    val iconContainerBg = if (isDark) Color(0xFF2C2C2C) else Color(0xFFF5F5F5)

    val modifier = if (!isDark) {
        Modifier.shadow(elevation = 2.dp, shape = RoundedCornerShape(24.dp), spotColor = Color.LightGray)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(116.dp)
            .background(cardBg, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .padding(horizontal = 24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(iconContainerBg, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = model.icon,
                contentDescription = null,
                tint = model.iconTint,
                modifier = Modifier.size(28.dp)
            )
        }

        Spacer(modifier = Modifier.width(20.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(model.titleRes),
                color = textColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(Res.string.library_items_count, model.count),
                color = subtitleColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )
        }
        StackIconDummy(isDark = isDark, baseColor = model.iconTint)
    }
}

@Composable
fun StackIconDummy(isDark: Boolean, baseColor: Color) {
    val borderColor = if (isDark) Color(0xFF1E1E1E) else Color.White

    Box(
        modifier = Modifier
            .width(64.dp)
            .height(54.dp),
        contentAlignment = Alignment.CenterEnd
    ) {
        Box(
            modifier = Modifier
                .padding(end = 24.dp)
                .width(32.dp)
                .height(40.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(baseColor.copy(alpha = 0.2f))
                .border(1.5.dp, borderColor, RoundedCornerShape(8.dp))
        )
        Box(
            modifier = Modifier
                .padding(end = 12.dp)
                .width(36.dp)
                .height(46.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(baseColor.copy(alpha = 0.4f))
                .border(1.5.dp, borderColor, RoundedCornerShape(8.dp))
        )
        Box(
            modifier = Modifier
                .width(40.dp)
                .height(52.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(baseColor.copy(alpha = 0.8f))
                .border(1.5.dp, borderColor, RoundedCornerShape(8.dp))
        )
    }
}