@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.search.presentation

import androidx.compose.foundation.layout.BoxWithConstraints
import dev.sander212.omnimedia.core.ui.components.OmniBasicTextField
import kotlin.math.max

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.MediaPosterRatingBadges
import dev.sander212.omnimedia.core.ui.components.OmniMediaRowSkeleton
import dev.sander212.omnimedia.core.ui.components.OmniPosterGridSkeleton
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.media.presentation.list.MediaListScreen
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

class SearchScreen(
    private val sessionKey: String = ""
) : Screen {
    override val key: cafe.adriel.voyager.core.screen.ScreenKey
        get() = "tab_search_$sessionKey"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<SearchScreenModel>()
        val state by screenModel.state.collectAsState()

        val bgColor = if (isSystemInDarkTheme()) Color(0xFF121212) else Color(0xFFFAFAFA)
        val onBgColor = MaterialTheme.colorScheme.onBackground

        if (state.isFilterSheetVisible) {
            ModalBottomSheet(
                onDismissRequest = { screenModel.onEvent(SearchEvent.SetFilterSheetVisibility(false)) },
                containerColor = bgColor,
                dragHandle = { BottomSheetDefaults.DragHandle() }
            ) {
                FilterBottomSheetContent(
                    filters = state.filters,
                    allGenres = state.allGenres,
                    onEvent = screenModel::onEvent
                )
            }
        }

        val hasActiveFilters = state.appliedFilters.selectedGenres.isNotEmpty() ||
                state.appliedFilters.selectedDecades.isNotEmpty() ||
                state.appliedFilters.exactYear.length == 4 ||
                state.appliedFilters.selectedCertification != null
        val isSearchOrFilterMode = state.query.isNotBlank() || hasActiveFilters || state.selectedCategoryIndex != 0

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            val searchColumnCount = max(2, ((maxWidth - 32.dp) / 126.dp).toInt())
            val activeColumns = if (isSearchOrFilterMode) searchColumnCount else 2

            LazyVerticalGrid(
                columns = GridCells.Fixed(activeColumns),
                contentPadding = PaddingValues(top = statusBarTop + 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item(key = "search_bar", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        SearchBarUI(
                            query = state.query,
                            onQueryChange = { screenModel.onEvent(SearchEvent.OnQueryChanged(it)) },
                            onFilterClick = { screenModel.onEvent(SearchEvent.SetFilterSheetVisibility(true)) }
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                    }
                }

                item(key = "category_chips", span = { GridItemSpan(maxLineSpan) }) {
                    Column {
                        CategoryChips(
                            selectedIndex = state.selectedCategoryIndex,
                            onSelect = { screenModel.onEvent(SearchEvent.OnCategorySelected(it)) }
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                if (isSearchOrFilterMode) {
                    if (state.isSearching) {
                        item(key = "search_skeleton", span = { GridItemSpan(maxLineSpan) }) {
                            OmniPosterGridSkeleton(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(540.dp)
                            )
                        }
                    } else if (state.searchError != null && state.searchResults.isEmpty()) {
                        item(key = "search_error", span = { GridItemSpan(maxLineSpan) }) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .padding(horizontal = 24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = stringResource(Res.string.error_loading),
                                    color = onBgColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Button(
                                    onClick = { screenModel.onEvent(SearchEvent.OnRetry) },
                                    shape = RoundedCornerShape(16.dp)
                                ) {
                                    Text(text = stringResource(Res.string.try_again))
                                }
                            }
                        }
                    } else if (state.searchResults.isEmpty()) {
                        item(key = "search_empty", span = { GridItemSpan(maxLineSpan) }) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = stringResource(Res.string.search_no_results),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                                )
                            }
                        }
                    } else {
                        itemsIndexed(
                            items = state.searchResults,
                            key = { index, item -> "result_${index}_${item.mediaType.name}_${item.id}" }
                        ) { index, item ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(gridCellHorizontalPadding(index, searchColumnCount))
                                    .padding(bottom = 8.dp)
                            ) {
                                TrendingItemUI(
                                    item = item,
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { navigator.push(MediaDetailScreen(item)) }
                                )
                            }

                            if (index == state.searchResults.lastIndex && !state.isPaginating && state.canLoadMore && state.searchError == null) {
                                LaunchedEffect(key1 = index) {
                                    screenModel.onEvent(SearchEvent.LoadNextPage)
                                }
                            }
                        }

                        if (state.isPaginating) {
                            item(key = "search_paginating", span = { GridItemSpan(maxLineSpan) }) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }
                        } else if (state.searchError != null) {
                            item(key = "search_pagination_error", span = { GridItemSpan(maxLineSpan) }) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = stringResource(Res.string.error_loading),
                                        color = onBgColor.copy(alpha = 0.75f),
                                        fontSize = 13.sp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = { screenModel.onEvent(SearchEvent.LoadNextPage) },
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Text(text = stringResource(Res.string.try_again))
                                    }
                                }
                            }
                        }
                    }
                } else {
                    item(key = "trending_section", span = { GridItemSpan(maxLineSpan) }) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(Res.string.trending_this_week),
                                color = onBgColor,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 24.dp)
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            if (state.isLoading && state.trendingItems.isEmpty()) {
                                OmniMediaRowSkeleton()
                            } else if (state.error != null && state.trendingItems.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(165.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(Res.string.error_loading),
                                        color = Color.Red
                                    )
                                }
                            } else {
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 24.dp),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                                ) {
                                    items(state.trendingItems, key = { it.canonicalKey }) { item ->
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
                        }
                    }

                    itemsIndexed(
                        items = state.randomGenres,
                        key = { _, genre -> "genre_${genre.id}" }
                    ) { index, genre ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(gridCellHorizontalPadding(index, 2))
                        ) {
                            GenreCard(
                                genre = genre,
                                onClick = {
                                    navigator.push(
                                        MediaListScreen(
                                            genreId = genre.id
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
}

@Composable
fun SearchBarUI(query: String, onQueryChange: (String) -> Unit, onFilterClick: () -> Unit) {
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
        Icon(
            Icons.Default.Search,
            contentDescription = stringResource(Res.string.common_search),
            tint = hintColor,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(stringResource(Res.string.search_hint), color = hintColor, fontSize = 15.sp)
            }
            OmniBasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = TextStyle(color = textColor, fontSize = 15.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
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
        Icon(
            imageVector = Icons.Default.Tune,
            contentDescription = stringResource(Res.string.common_filter),
            tint = hintColor,
            modifier = Modifier
                .size(24.dp)
                .clickable { onFilterClick() }
        )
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

private fun gridCellHorizontalPadding(index: Int, columnCount: Int): PaddingValues {
    val safeCols = columnCount.coerceAtLeast(1)
    if (safeCols == 1) return PaddingValues(horizontal = 24.dp)
    val col = index % safeCols
    val totalCellPad = 16.dp + 32.dp / safeCols
    val startPad = 24.dp - (32.dp / safeCols) * col
    val endPad = totalCellPad - startPad
    return PaddingValues(start = startPad, end = endPad)
}

@Composable
fun TrendingItemUI(
    item: MediaPreview,
    modifier: Modifier = Modifier.width(110.dp),
    onClick: () -> Unit
) {
    Column(modifier = modifier.clickable { onClick() }) {
        Box(
            modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp))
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

@Composable
fun GenreCard(genre: GenreUiModel, onClick: () -> Unit) {
    val isDark = isSystemInDarkTheme()

    val darkGradient = Brush.linearGradient(
        colors = listOf(
            genre.color.copy(alpha = 0.5f),
            genre.color.copy(alpha = 0.1f)
        )
    )
    val darkBorder = genre.color.copy(alpha = 0.4f)

    val lightColorStart = genre.color
    val lightColorEnd = genre.color.copy(alpha = 0.65f)

    val lightGradient = Brush.linearGradient(
        colors = listOf(lightColorStart, lightColorEnd),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )
    val lightBorder = genre.color.copy(alpha = 0.2f)

    val backgroundBrush = if (isDark) darkGradient else lightGradient
    val borderColor = if (isDark) darkBorder else lightBorder

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(80.dp)
            .run {
                if (!isDark) {
                    shadow(
                        elevation = 6.dp,
                        shape = RoundedCornerShape(16.dp),
                        spotColor = genre.color.copy(alpha = 0.4f),
                        ambientColor = genre.color.copy(alpha = 0.2f)
                    )
                } else this
            }
            .clip(RoundedCornerShape(16.dp))
            .background(backgroundBrush)
            .border(
                width = 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        if (!isDark) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.15f),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.05f)
                            )
                        )
                    )
            )
        }
        Text(
            text = stringResource(genre.nameRes),
            color = Color.White,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FilterBottomSheetContent(
    filters: SearchFilterState,
    allGenres: List<GenreUiModel>,
    onEvent: (SearchEvent) -> Unit
) {
    val onSurface = MaterialTheme.colorScheme.onBackground
    val primary = MaterialTheme.colorScheme.primary

    val chipBg = if (isSystemInDarkTheme()) Color(0xFF2A2A2A) else Color(0xFFE0E0E0)
    val chipTextUnselected = if (isSystemInDarkTheme()) Color.White else Color.Black
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                )
            }
            .padding(horizontal = 24.dp, vertical = 16.dp)
            .verticalScroll(scrollState)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(Res.string.filter_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, color = onSurface)
            TextButton(onClick = { onEvent(SearchEvent.ResetFilters) }) {
                Text(stringResource(Res.string.filter_reset), color = primary)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(stringResource(Res.string.filter_genre), fontSize = 12.sp, color = onSurface.copy(alpha = 0.5f), fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(12.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            allGenres.forEach { genre ->
                val isSelected = filters.selectedGenres.contains(genre.id)
                FilterChipUI(
                    text = stringResource(genre.nameRes),
                    isSelected = isSelected,
                    onClick = { onEvent(SearchEvent.ToggleGenreFilter(genre.id)) },
                    selectedBgColor = primary,
                    unselectedBgColor = chipBg,
                    unselectedTextColor = chipTextUnselected
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(stringResource(Res.string.filter_release_period), fontSize = 12.sp, color = onSurface.copy(alpha = 0.5f), fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(12.dp))
        val decades = listOf(
            1950 to Res.string.filter_decade_50s,
            1960 to Res.string.filter_decade_60s,
            1970 to Res.string.filter_decade_70s,
            1980 to Res.string.filter_decade_80s,
            1990 to Res.string.filter_decade_90s,
            2000 to Res.string.filter_decade_2000s,
            2010 to Res.string.filter_decade_2010s,
            2020 to Res.string.filter_decade_2020s
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            decades.forEach { (year, labelRes) ->
                FilterChipUI(
                    text = stringResource(labelRes),
                    isSelected = filters.selectedDecades.contains(year),
                    onClick = { onEvent(SearchEvent.ToggleDecadeFilter(year)) },
                    selectedBgColor = primary,
                    unselectedBgColor = chipBg,
                    unselectedTextColor = chipTextUnselected
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        var isYearFocused by remember { mutableStateOf(false) }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .background(chipBg, RoundedCornerShape(12.dp))
                .border(
                    width = if (isYearFocused) 1.5.dp else 1.dp,
                    color = if (isYearFocused) primary else onSurface.copy(alpha = 0.1f),
                    shape = RoundedCornerShape(12.dp)
                )
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (filters.exactYear.isEmpty()) {
                    Text(stringResource(Res.string.filter_exact_year_hint), color = onSurface.copy(alpha = 0.5f), fontSize = 14.sp)
                }
                OmniBasicTextField(
                    value = filters.exactYear,
                    onValueChange = { next ->
                        onEvent(SearchEvent.SetExactYearFilter(next))
                        if (next.length == 4 && filters.exactYear.length < 4) {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        }
                    },
                    valueFilter = { s -> s.filter { char -> char.isDigit() }.take(4) },
                    textStyle = TextStyle(color = onSurface, fontSize = 14.sp),
                    cursorBrush = SolidColor(primary),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { isYearFocused = it.isFocused }
                )
            }
            if (filters.exactYear.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .clickable { onEvent(SearchEvent.SetExactYearFilter("")) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = null,
                        tint = onSurface.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            if (isYearFocused) {
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(primary)
                        .clickable {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Text(stringResource(Res.string.filter_age_rating), fontSize = 12.sp, color = onSurface.copy(alpha = 0.5f), fontWeight = FontWeight.SemiBold)
        Spacer(modifier = Modifier.height(12.dp))
        val certs = listOf("G", "PG", "PG-13", "R", "NC-17", "TV-14", "TV-MA")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            certs.forEach { cert ->
                FilterChipUI(
                    text = cert,
                    isSelected = filters.selectedCertification == cert,
                    onClick = { onEvent(SearchEvent.SetCertificationFilter(if (filters.selectedCertification == cert) null else cert)) },
                    selectedBgColor = primary,
                    unselectedBgColor = chipBg,
                    unselectedTextColor = chipTextUnselected
                )
            }
        }
        Spacer(modifier = Modifier.height(28.dp))

        Button(
            onClick = {
                focusManager.clearFocus()
                keyboardController?.hide()
                onEvent(SearchEvent.ApplyFilters)
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = primary,
                contentColor = Color.White
            )
        ) {
            Text(
                text = stringResource(Res.string.filter_apply),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.navigationBarsPadding().height(20.dp))
    }
}

@Composable
fun FilterChipUI(text: String, isSelected: Boolean, onClick: () -> Unit, selectedBgColor: Color, unselectedBgColor: Color, unselectedTextColor: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (isSelected) selectedBgColor else unselectedBgColor)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = if (isSelected) Color.White else unselectedTextColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
