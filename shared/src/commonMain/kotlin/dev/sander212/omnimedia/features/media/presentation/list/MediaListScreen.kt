package dev.sander212.omnimedia.features.media.presentation.list

import dev.sander212.omnimedia.core.ui.components.OmniBackButton

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.components.OmniPosterGridSkeleton
import dev.sander212.omnimedia.features.home.presentation.MediaCardItem
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

data class MediaListScreen(
    val type: MediaType? = null,
    val genreId: Int? = null
) : Screen {
    override val key: ScreenKey = uniqueScreenKey
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<MediaListScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(Unit) {
            screenModel.onEvent(MediaListEvent.OnInit(type, genreId))
        }

        val bgColor = if (isSystemInDarkTheme()) Color(0xFF121212) else Color(0xFFFAFAFA)
        val gridState = rememberLazyGridState()

        val genreNameRes = genreId?.let(::resolveGenreTitleResource)
        val screenTitle = when {
            genreNameRes != null -> stringResource(genreNameRes)
            type == MediaType.MOVIE -> stringResource(Res.string.all_movies)
            type == MediaType.SERIAL -> stringResource(Res.string.all_serials)
            type == MediaType.ANIME -> stringResource(Res.string.all_anime)
            else -> stringResource(Res.string.common_media)
        }

        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bgColor)
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 16.dp, start = 16.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OmniBackButton(onClick = { navigator.pop() })
                    Spacer(modifier = Modifier.width(16.dp))
                    Text(text = screenTitle, color = MaterialTheme.colorScheme.onBackground, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                }
            },
            containerColor = bgColor
        ) { paddingValues ->
            Box(modifier = Modifier.fillMaxSize().padding(paddingValues)) {
                when {
                    state.isLoading && state.items.isEmpty() -> {
                        OmniPosterGridSkeleton()
                    }
                    state.error != null && state.items.isEmpty() -> {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(Res.string.error_loading),
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(onClick = { screenModel.onEvent(MediaListEvent.OnRetry) }) {
                                Text(text = stringResource(Res.string.try_again))
                            }
                        }
                    }
                    state.items.isEmpty() -> {
                        Text(
                            text = stringResource(Res.string.media_list_empty),
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontSize = 15.sp,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                    else -> {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(110.dp),
                            state = gridState,
                            contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(24.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(state.items, key = { it.canonicalKey }) { item ->
                                MediaCardItem(item = item, onClick = { navigator.push(MediaDetailScreen(item)) })
                            }
                            if (state.isLoadingMore) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(32.dp), color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            } else if (state.error != null) {
                                item(span = { GridItemSpan(maxLineSpan) }) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Text(
                                            text = stringResource(Res.string.error_loading),
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                                            fontSize = 13.sp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        OutlinedButton(onClick = { screenModel.onEvent(MediaListEvent.OnRetry) }) {
                                            Text(text = stringResource(Res.string.try_again))
                                        }
                                    }
                                }
                            }
                        }

                        val isAtBottom by remember {
                            derivedStateOf {
                                val layoutInfo = gridState.layoutInfo
                                val lastVisible = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
                                layoutInfo.totalItemsCount > 0 && lastVisible >= layoutInfo.totalItemsCount - 4
                            }
                        }

                        LaunchedEffect(isAtBottom, state.items.size) {
                            if (isAtBottom && !state.isLoadingMore && !state.isEndOfPagination && state.error == null) {
                                screenModel.onEvent(MediaListEvent.LoadMore)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun resolveGenreTitleResource(genreId: Int): StringResource? = when (genreId) {
    28 -> Res.string.genre_action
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
    878 -> Res.string.genre_scifi
    53 -> Res.string.genre_thriller
    10752 -> Res.string.genre_war
    37 -> Res.string.genre_western
    10762 -> Res.string.genre_kids
    10764 -> Res.string.genre_reality
    10767 -> Res.string.genre_talk
    else -> null
}