package dev.sander212.omnimedia.features.search.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.media.presentation.list.MediaListScreen
import org.jetbrains.compose.resources.stringResource
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

class SearchScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<SearchScreenModel>()
        val state by screenModel.state.collectAsState()

        val bgColor = if (isSystemInDarkTheme()) Color(0xFF121212) else Color(0xFFFAFAFA)
        val onBgColor = MaterialTheme.colorScheme.onBackground

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .padding(top = 16.dp)
        ) {
            SearchBarUI(
                query = state.query,
                onQueryChange = { screenModel.onEvent(SearchEvent.OnQueryChanged(it)) }
            )

            Spacer(modifier = Modifier.height(20.dp))

            CategoryChips(
                selectedIndex = state.selectedCategoryIndex,
                onSelect = { screenModel.onEvent(SearchEvent.OnCategorySelected(it)) }
            )

            Spacer(modifier = Modifier.height(24.dp))

            if (state.query.isNotBlank()) {
                if (state.isSearching) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                } else if (state.searchResults.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Нічого не знайдено", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                    }
                } else {
                    LazyVerticalGrid(
                        columns = GridCells.Adaptive(110.dp),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalArrangement = Arrangement.spacedBy(24.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(state.searchResults) { item ->
                            TrendingItemUI(item) { navigator.push(MediaDetailScreen(item)) }
                        }
                    }
                }
            } else {
                Text(
                    text = stringResource(Res.string.trending_this_week),
                    color = onBgColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            Spacer(modifier = Modifier.height(16.dp))

            if (state.isLoading && state.trendingItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(165.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            } else if (state.error != null && state.trendingItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxWidth().height(165.dp), contentAlignment = Alignment.Center) {
                    Text(text = "Error loading trends", color = Color.Red)
                }
            } else {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(state.trendingItems) { item ->
                        TrendingItemUI(item) { navigator.push(MediaDetailScreen(item)) }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stringResource(Res.string.explore_genres),
                color = onBgColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(state.randomGenres) { genre ->
                    GenreCard(genre = genre, onClick = {
                        navigator.push(
                            MediaListScreen(
                                genreId = genre.id,
                                genreNameRes = genre.nameRes
                            )
                        )
                    })
                }
            }
        }
    }
}

@Composable
fun SearchBarUI(query: String, onQueryChange: (String) -> Unit) {
    val barBg = if (isSystemInDarkTheme()) Color(0xFF232323) else Color(0xFFEEEEEE)
    val textColor = MaterialTheme.colorScheme.onBackground
    val hintColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .height(52.dp)
            .background(barBg, RoundedCornerShape(26.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Default.Search, contentDescription = "Search", tint = hintColor, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(stringResource(Res.string.search_hint), color = hintColor, fontSize = 15.sp)
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = TextStyle(color = textColor, fontSize = 15.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.fillMaxWidth(),

                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Search
                ),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }
                )
            )
        }
        Icon(Icons.Default.Tune, contentDescription = "Filter", tint = hintColor, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun CategoryChips(selectedIndex: Int, onSelect: (Int) -> Unit) {
    val categories = listOf(Res.string.cat_all, Res.string.cat_movies, Res.string.cat_series, Res.string.cat_anime)
    val unselectedBg = if (isSystemInDarkTheme()) Color(0xFF232323) else Color(0xFFEEEEEE)
    val unselectedText = if (isSystemInDarkTheme()) Color.White else Color.Black

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        categories.forEachIndexed { index, titleRes ->
            val isSelected = selectedIndex == index
            val bgColor = if (isSelected) MaterialTheme.colorScheme.primary else unselectedBg
            val textColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else unselectedText

            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp)
                    .background(bgColor, RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(titleRes),
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun TrendingItemUI(item: MediaPreview, onClick: () -> Unit) {
    val ratingValue = item.rating.toDoubleOrNull() ?: 0.0
    val ratingColor = when {
        ratingValue >= 7.0 -> Color(0xFF4CAF50)
        ratingValue >= 4.0 -> Color(0xFFFFA000)
        else -> Color(0xFFE53935)
    }

    Column(modifier = Modifier.width(110.dp).clickable { onClick() }) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp))
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            Box(
                modifier = Modifier
                    .padding(6.dp)
                    .background(ratingColor, RoundedCornerShape(6.dp))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
                    .align(Alignment.TopEnd)
            ) {
                Text(text = item.rating, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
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

@Composable
fun GenreCard(genre: GenreUiModel, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    colors = listOf(
                        genre.color.copy(alpha = 0.5f),
                        genre.color.copy(alpha = 0.1f)
                    )
                )
            )
            .border(
                width = 1.dp,
                color = genre.color.copy(alpha = 0.4f),
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(genre.nameRes),
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}}