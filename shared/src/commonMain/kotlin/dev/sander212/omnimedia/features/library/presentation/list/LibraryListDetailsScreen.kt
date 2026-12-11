package dev.sander212.omnimedia.features.library.presentation.list

import dev.sander212.omnimedia.core.ui.components.OmniBackButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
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
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.MediaPosterRatingBadges
import dev.sander212.omnimedia.core.ui.components.OmniPosterGridSkeleton
import dev.sander212.omnimedia.features.importer.presentation.ImportScreen
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.library.presentation.components.LibrarySearchBar
import dev.sander212.omnimedia.features.library.presentation.components.LibrarySearchEmptyState
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

data class LibraryListDetailsScreen(
    val listType: LibraryListType,
    val mediaType: MediaType,
    val userId: String? = null
) : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<LibraryListDetailsScreenModel>()
        val state by screenModel.state.collectAsState()

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val onBgColor = MaterialTheme.colorScheme.onBackground

        LaunchedEffect(listType, mediaType, userId) {
            screenModel.loadList(listType, mediaType, userId)
        }

        val titleRes = when (listType) {
            LibraryListType.FAVORITES -> Res.string.library_list_favorites
            LibraryListType.PLAN_TO_WATCH -> Res.string.library_list_plan_to_watch
            LibraryListType.WATCHED -> Res.string.library_list_watched
            LibraryListType.DROPPED -> Res.string.library_list_dropped
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OmniBackButton(onClick = { navigator.pop() })
                Spacer(modifier = Modifier.width(16.dp))
                Text(
                    text = stringResource(titleRes),
                    color = onBgColor,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (userId == null) {
                    val importAccent = Color(0xFF5A75B3)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (isDark) importAccent.copy(alpha = 0.18f) else importAccent.copy(alpha = 0.12f),
                        border = BorderStroke(
                            width = 1.dp,
                            color = importAccent.copy(alpha = if (isDark) 0.45f else 0.35f)
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { navigator.push(ImportScreen(initialDefaultListType = listType)) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Download,
                                contentDescription = null,
                                tint = if (isDark) Color(0xFF9FB4E8) else importAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(Res.string.import_button_short),
                                color = if (isDark) Color.White else Color(0xFF1F2A44),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (state.isLoading) {
                OmniPosterGridSkeleton()
            } else if (state.allItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = stringResource(Res.string.library_list_empty),
                        color = onBgColor.copy(alpha = 0.5f),
                        fontSize = 16.sp
                    )
                }
            } else {
                LibrarySearchBar(
                    query = state.searchQuery,
                    placeholder = stringResource(Res.string.library_list_search_hint),
                    onQueryChange = screenModel::onSearchQueryChanged,
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 16.dp)
                )

                if (state.items.isEmpty()) {
                    LibrarySearchEmptyState(
                        query = state.searchQuery,
                        onClearClick = { screenModel.onSearchQueryChanged("") },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(110.dp),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.items, key = { "${it.mediaType.name}_${it.id}" }) { item ->
                            LibraryGridItem(item) {
                                navigator.push(MediaDetailScreen(item))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryGridItem(item: MediaPreview, onClick: () -> Unit) {
    Column(modifier = Modifier.width(110.dp).clickable { onClick() }) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(16.dp))
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            MediaPosterRatingBadges(item = item, compact = true)
        }
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = item.title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
