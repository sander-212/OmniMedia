@file:OptIn(ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.discover.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.TurnedInNot
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.OmniBasicTextField
import dev.sander212.omnimedia.core.ui.components.rememberOmniShimmerBrush
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverCardItem
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverRatingSource
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class SwipeDirection {
    LEFT,
    RIGHT
}

class DiscoverScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<DiscoverScreenModel>()
        val state by screenModel.state.collectAsState()

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF101114) else Color(0xFFFAFAFA)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            AnimatedContent(
                targetState = state.stage,
                transitionSpec = {
                    fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                },
                label = "discoverStageTransition"
            ) { stage ->
                when (stage) {
                    DiscoverStage.SETUP -> {
                        DiscoverSetupContent(
                            state = state,
                            onEvent = screenModel::onEvent
                        )
                    }

                    DiscoverStage.SWIPING -> {
                        DiscoverSwipingContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onCardClick = { item ->
                                navigator.push(MediaDetailScreen(item.toMediaPreview()))
                            }
                        )
                    }

                    DiscoverStage.MATCHED -> {
                        DiscoverMatchedContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onCardClick = { item ->
                                navigator.push(MediaDetailScreen(item.toMediaPreview()))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverSetupContent(
    state: DiscoverState,
    onEvent: (DiscoverEvent) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF101114) else Color(0xFFFAFAFA)
    val cardBg = if (isDark) Color(0xFF17181D) else Color(0xFFFFFFFF)
    val trackBg = if (isDark) Color(0xFF17181D) else Color(0xFFF1F2F6)
    val chipBg = if (isDark) Color(0xFF1B1D24) else Color(0xFFFFFFFF)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF8E93A2) else Color(0xFF666B78)
    val primary = MaterialTheme.colorScheme.primary

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.discover_title),
                    color = onBgColor,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp
                )
                if (state.hasActiveFilters) {
                    TextButton(
                        onClick = { onEvent(DiscoverEvent.OnResetFilters) },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.filter_reset),
                            color = primary,
                            fontWeight = FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                }
            }

            Text(
                text = stringResource(Res.string.discover_subtitle),
                color = secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 1. Category Selector (Unified Segmented Control)
            SetupSectionHeader(
                title = stringResource(Res.string.discover_category_label),
                secondaryText = secondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            DiscoverSegmentedControl(
                options = listOf(
                    0 to stringResource(Res.string.cat_all),
                    1 to stringResource(Res.string.cat_movies),
                    2 to stringResource(Res.string.cat_series),
                    3 to stringResource(Res.string.cat_anime)
                ),
                selectedOption = state.categoryIndex,
                trackColor = trackBg,
                selectedColor = primary,
                borderColor = borderColor,
                onBgColor = onBgColor,
                onSelect = { onEvent(DiscoverEvent.OnCategorySelected(it)) }
            )

            Spacer(modifier = Modifier.height(24.dp))

            // 2. Genres Selector (up to 5, monochrome + accent)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SetupSectionHeader(
                    title = stringResource(Res.string.discover_genres_label, state.selectedGenres.size),
                    secondaryText = secondaryText
                )
                if (state.profileFavoriteGenres.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(cardBg)
                            .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                            .clickable { onEvent(DiscoverEvent.OnApplyProfileGenres) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(Res.string.discover_use_profile_genres),
                            color = onBgColor.copy(alpha = 0.85f),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(Res.string.discover_genres_hint),
                color = secondaryText.copy(alpha = 0.8f),
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            val maxReached = state.selectedGenres.size >= DiscoverScreenModel.MAX_GENRES
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                state.availableGenres.forEach { genre ->
                    val isSelected = genre.id in state.selectedGenres
                    val isDisabled = maxReached && !isSelected
                    Box(modifier = Modifier.alpha(if (isDisabled) 0.42f else 1f)) {
                        DiscoverOptionChip(
                            text = stringResource(genre.nameRes),
                            isSelected = isSelected,
                            selectedBg = primary,
                            unselectedBg = chipBg,
                            onBgColor = onBgColor,
                            borderColor = borderColor,
                            enabled = !isDisabled || isSelected,
                            onClick = { onEvent(DiscoverEvent.OnToggleGenre(genre.id)) }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 3. Rating Source Selector (Unified Segmented Control)
            SetupSectionHeader(
                title = stringResource(Res.string.discover_rating_source_label),
                secondaryText = secondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            DiscoverSegmentedControl(
                options = listOf(
                    DiscoverRatingSource.TMDB to stringResource(Res.string.discover_rating_source_tmdb),
                    DiscoverRatingSource.OMNI to stringResource(Res.string.discover_rating_source_omni),
                    DiscoverRatingSource.COMBINED to stringResource(Res.string.discover_rating_source_combined)
                ),
                selectedOption = state.ratingSource,
                trackColor = trackBg,
                selectedColor = primary,
                borderColor = borderColor,
                onBgColor = onBgColor,
                onSelect = { onEvent(DiscoverEvent.OnRatingSourceSelected(it)) }
            )

            Spacer(modifier = Modifier.height(22.dp))

            // 4. Minimum Rating
            SetupSectionHeader(
                title = stringResource(Res.string.discover_min_rating_label),
                secondaryText = secondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            val ratingThresholds = listOf(0.0, 6.0, 7.0, 7.5, 8.0, 8.5)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                ratingThresholds.forEach { threshold ->
                    val isSelected = state.minRating == threshold
                    val label = if (threshold == 0.0) {
                        stringResource(Res.string.discover_rating_any)
                    } else {
                        "★ $threshold+"
                    }
                    DiscoverOptionChip(
                        text = label,
                        isSelected = isSelected,
                        selectedBg = primary,
                        unselectedBg = chipBg,
                        onBgColor = onBgColor,
                        borderColor = borderColor,
                        onClick = { onEvent(DiscoverEvent.OnMinRatingSelected(threshold)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 5. Release Period (Decades + Exact Year)
            SetupSectionHeader(
                title = stringResource(Res.string.discover_release_period_label),
                secondaryText = secondaryText
            )
            Spacer(modifier = Modifier.height(10.dp))
            val decades = listOf(
                1970 to "70s",
                1980 to "80s",
                1990 to "90s",
                2000 to "2000s",
                2010 to "2010s",
                2020 to "2020s"
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                decades.forEach { (decade, label) ->
                    DiscoverOptionChip(
                        text = label,
                        isSelected = decade in state.selectedDecades,
                        selectedBg = primary,
                        unselectedBg = chipBg,
                        onBgColor = onBgColor,
                        borderColor = borderColor,
                        onClick = { onEvent(DiscoverEvent.OnToggleDecade(decade)) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .background(cardBg, RoundedCornerShape(14.dp))
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (state.exactYear.isEmpty()) {
                    Text(
                        text = stringResource(Res.string.filter_exact_year_hint),
                        color = secondaryText.copy(alpha = 0.7f),
                        fontSize = 14.sp
                    )
                }
                OmniBasicTextField(
                    value = state.exactYear,
                    onValueChange = { onEvent(DiscoverEvent.OnExactYearChanged(it)) },
                    valueFilter = { s -> s.filter { char -> char.isDigit() }.take(4) },
                    textStyle = TextStyle(color = onBgColor, fontSize = 14.sp),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            // 6. Exclude Library Items Switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardBg)
                    .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                    .clickable { onEvent(DiscoverEvent.OnToggleExcludeLibrary(!state.excludeLibraryItems)) }
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = stringResource(Res.string.discover_hide_library_title),
                        color = onBgColor,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(Res.string.discover_hide_library_subtitle),
                        color = secondaryText,
                        fontSize = 12.sp,
                        lineHeight = 16.sp
                    )
                }
                Switch(
                    checked = state.excludeLibraryItems,
                    onCheckedChange = { onEvent(DiscoverEvent.OnToggleExcludeLibrary(it)) },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = primary
                    )
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Bottom CTA
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Button(
                onClick = { onEvent(DiscoverEvent.OnStartSwiping) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Explore,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(Res.string.discover_start_button),
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }
}

@Composable
private fun SetupSectionHeader(title: String, secondaryText: Color) {
    Text(
        text = title,
        color = secondaryText,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp
    )
}

@Composable
private fun <T> DiscoverSegmentedControl(
    options: List<Pair<T, String>>,
    selectedOption: T,
    trackColor: Color,
    selectedColor: Color,
    borderColor: Color,
    onBgColor: Color,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(trackColor)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEach { (value, label) ->
            val isSelected = value == selectedOption
            val pillBg by animateColorAsState(
                targetValue = if (isSelected) selectedColor else Color.Transparent,
                animationSpec = tween(180),
                label = "segmentPillBg"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else onBgColor.copy(alpha = 0.72f),
                animationSpec = tween(180),
                label = "segmentTextColor"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(pillBg)
                    .clickable { onSelect(value) }
                    .padding(vertical = 10.dp, horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 13.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun DiscoverOptionChip(
    text: String,
    isSelected: Boolean,
    selectedBg: Color,
    unselectedBg: Color,
    onBgColor: Color,
    borderColor: Color,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (isSelected) selectedBg else unselectedBg,
        animationSpec = tween(160),
        label = "optChipBg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (isSelected) selectedBg else borderColor,
        animationSpec = tween(160),
        label = "optChipBorder"
    )
    val textColor by animateColorAsState(
        targetValue = if (isSelected) Color.White else onBgColor.copy(alpha = 0.85f),
        animationSpec = tween(160),
        label = "optChipText"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(1.dp, chipBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun DiscoverSwipingContent(
    state: DiscoverState,
    onEvent: (DiscoverEvent) -> Unit,
    onCardClick: (DiscoverCardItem) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF8E93A2) else Color(0xFF666B78)
    val surfaceBg = if (isDark) Color(0xFF17181D) else Color(0xFFFFFFFF)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val primary = MaterialTheme.colorScheme.primary
    val accentBlue = if (isDark) Color(0xFF7B96CC) else primary

    var pendingSwipeDirection by remember { mutableStateOf<SwipeDirection?>(null) }
    var dragProgress by remember { mutableStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.discover_title),
                color = onBgColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Minimalist capsule progress indicator pill (e.g. 1 / 3)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(surfaceBg)
                        .border(1.dp, borderColor, RoundedCornerShape(50))
                        .clickable(enabled = state.likedItems.isNotEmpty()) {
                            onEvent(DiscoverEvent.OnShowPartialMatches)
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    repeat(state.targetLikesCount) { idx ->
                        val filled = idx < state.likedItems.size
                        val segColor by animateColorAsState(
                            targetValue = if (filled) accentBlue else onBgColor.copy(alpha = 0.14f),
                            animationSpec = tween(200),
                            label = "topBarSegColor"
                        )
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(segColor)
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            Res.string.discover_matches_progress,
                            state.likedItems.size,
                            state.targetLikesCount
                        ),
                        color = onBgColor.copy(alpha = 0.88f),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp
                    )
                }

                // Minimalist Filter Setup Button
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(surfaceBg)
                        .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                        .clickable { onEvent(DiscoverEvent.OnBackToSetup) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = stringResource(Res.string.discover_change_filters),
                        tint = onBgColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Main Card Area
        val currentCard = state.currentCard
        val nextCard = state.nextCard

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            when {
                state.isLoadingDeck || (currentCard == null && state.isLoadingMore) -> {
                    DiscoverDeckSkeleton()
                }

                state.error != null && currentCard == null -> {
                    DiscoverEmptyOrErrorState(
                        title = stringResource(Res.string.error_loading),
                        subtitle = state.error,
                        primaryButtonText = stringResource(Res.string.try_again),
                        onPrimaryClick = { onEvent(DiscoverEvent.OnRetryLoading) },
                        secondaryButtonText = stringResource(Res.string.discover_change_filters),
                        onSecondaryClick = { onEvent(DiscoverEvent.OnBackToSetup) },
                        partialCount = state.likedItems.size,
                        onShowPartialClick = if (state.likedItems.isNotEmpty()) {
                            { onEvent(DiscoverEvent.OnShowPartialMatches) }
                        } else null
                    )
                }

                currentCard == null -> {
                    DiscoverEmptyOrErrorState(
                        title = stringResource(Res.string.discover_empty_title),
                        subtitle = stringResource(Res.string.discover_empty_subtitle),
                        primaryButtonText = stringResource(Res.string.discover_change_filters),
                        onPrimaryClick = { onEvent(DiscoverEvent.OnBackToSetup) },
                        secondaryButtonText = stringResource(Res.string.try_again),
                        onSecondaryClick = { onEvent(DiscoverEvent.OnSwipeAgain) },
                        partialCount = state.likedItems.size,
                        onShowPartialClick = if (state.likedItems.isNotEmpty()) {
                            { onEvent(DiscoverEvent.OnShowPartialMatches) }
                        } else null
                    )
                }

                else -> {
                    if (nextCard != null) {
                        key("next_${nextCard.mediaKey}") {
                            DiscoverPosterCardContent(
                                item = nextCard,
                                ratingSource = state.ratingSource,
                                isDark = isDark,
                                swipeProgress = 0f,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        scaleX = 0.95f
                                        scaleY = 0.95f
                                        translationY = 12.dp.toPx()
                                        alpha = 0.65f
                                    }
                            )
                        }
                    }

                    key("active_${currentCard.mediaKey}") {
                        SwipeablePosterCard(
                            item = currentCard,
                            ratingSource = state.ratingSource,
                            isDark = isDark,
                            programmaticSwipe = pendingSwipeDirection,
                            onDragProgressChanged = { dragProgress = it },
                            onSwipeHandled = { dir ->
                                pendingSwipeDirection = null
                                dragProgress = 0f
                                when (dir) {
                                    SwipeDirection.RIGHT -> onEvent(DiscoverEvent.OnSwipeRight)
                                    SwipeDirection.LEFT -> onEvent(DiscoverEvent.OnSwipeLeft)
                                }
                            },
                            onClick = { onCardClick(currentCard) }
                        )
                    }
                }
            }
        }

        val controlsEnabled = currentCard != null && pendingSwipeDirection == null && !state.isLoadingDeck
        MinimalSwipeBar(
            controlsEnabled = controlsEnabled,
            dragProgress = if (controlsEnabled) dragProgress else 0f,
            likedCount = state.likedItems.size,
            targetLikesCount = state.targetLikesCount,
            isDark = isDark,
            surfaceBg = surfaceBg,
            borderColor = borderColor,
            onBgColor = onBgColor,
            secondaryText = secondaryText,
            accentBlue = accentBlue,
            onPassClick = { pendingSwipeDirection = SwipeDirection.LEFT },
            onLikeClick = { pendingSwipeDirection = SwipeDirection.RIGHT }
        )
    }
}

@Composable
private fun MinimalSwipeBar(
    controlsEnabled: Boolean,
    dragProgress: Float,
    likedCount: Int,
    targetLikesCount: Int,
    isDark: Boolean,
    surfaceBg: Color,
    borderColor: Color,
    onBgColor: Color,
    secondaryText: Color,
    accentBlue: Color,
    onPassClick: () -> Unit,
    onLikeClick: () -> Unit
) {
    val leftPull = (-dragProgress).coerceIn(0f, 1f)
    val rightPull = dragProgress.coerceIn(0f, 1f)
    val passAccent = Color(0xFFD97373)

    val leftScale by animateFloatAsState(
        targetValue = 1f + 0.12f * leftPull,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "leftArrowScale"
    )
    val rightScale by animateFloatAsState(
        targetValue = 1f + 0.12f * rightPull,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "rightArrowScale"
    )

    val idleTint = if (controlsEnabled) onBgColor.copy(alpha = 0.82f) else secondaryText.copy(alpha = 0.35f)
    val leftTint by animateColorAsState(
        targetValue = if (leftPull > 0.12f) passAccent else idleTint,
        animationSpec = tween(140),
        label = "leftArrowTint"
    )
    val rightTint by animateColorAsState(
        targetValue = if (rightPull > 0.12f) accentBlue else idleTint,
        animationSpec = tween(140),
        label = "rightArrowTint"
    )

    val leftBg by animateColorAsState(
        targetValue = if (leftPull > 0.12f) passAccent.copy(alpha = 0.14f * leftPull + 0.04f) else surfaceBg,
        animationSpec = tween(140),
        label = "leftPillBg"
    )
    val rightBg by animateColorAsState(
        targetValue = if (rightPull > 0.12f) accentBlue.copy(alpha = 0.16f * rightPull + 0.04f) else surfaceBg,
        animationSpec = tween(140),
        label = "rightPillBg"
    )

    val leftBorder by animateColorAsState(
        targetValue = if (leftPull > 0.12f) passAccent.copy(alpha = 0.55f) else borderColor,
        animationSpec = tween(140),
        label = "leftPillBorder"
    )
    val rightBorder by animateColorAsState(
        targetValue = if (rightPull > 0.12f) accentBlue.copy(alpha = 0.6f) else borderColor,
        animationSpec = tween(140),
        label = "rightPillBorder"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 18.dp, start = 4.dp, end = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Pass Pill
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(46.dp)
                .scale(leftScale)
                .alpha(1f - 0.3f * rightPull)
                .clip(RoundedCornerShape(23.dp))
                .background(leftBg)
                .border(1.dp, leftBorder, RoundedCornerShape(23.dp))
                .clickable(enabled = controlsEnabled, onClick = onPassClick),
            contentAlignment = Alignment.Center
        ) {
            MinimalArrowIcon(
                pointLeft = true,
                color = leftTint,
                modifier = Modifier.width(26.dp).height(16.dp)
            )
        }

        // Center Minimalist Label + Subtle Progress Dots
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(Res.string.discover_swipe_it),
                color = if (isDark) Color(0xFFA8B3CF) else accentBlue.copy(alpha = 0.9f),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = 1.2.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(targetLikesCount) { idx ->
                    val filled = idx < likedCount
                    val dotColor by animateColorAsState(
                        targetValue = if (filled) accentBlue else onBgColor.copy(alpha = 0.16f),
                        animationSpec = tween(220),
                        label = "bottomDotColor"
                    )
                    Box(
                        modifier = Modifier
                            .size(width = if (filled) 12.dp else 5.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(dotColor)
                    )
                }
            }
        }

        // Right Like Pill
        Box(
            modifier = Modifier
                .width(72.dp)
                .height(46.dp)
                .scale(rightScale)
                .alpha(1f - 0.3f * leftPull)
                .clip(RoundedCornerShape(23.dp))
                .background(rightBg)
                .border(1.dp, rightBorder, RoundedCornerShape(23.dp))
                .clickable(enabled = controlsEnabled, onClick = onLikeClick),
            contentAlignment = Alignment.Center
        ) {
            MinimalArrowIcon(
                pointLeft = false,
                color = rightTint,
                modifier = Modifier.width(26.dp).height(16.dp)
            )
        }
    }
}

@Composable
private fun MinimalArrowIcon(
    pointLeft: Boolean,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.8.dp.toPx()
        val cy = size.height / 2f
        val startX = size.width * 0.12f
        val endX = size.width * 0.88f
        val headLength = size.height * 0.34f

        val path = Path().apply {
            if (pointLeft) {
                moveTo(endX, cy)
                lineTo(startX, cy)
                moveTo(startX + headLength, cy - headLength)
                lineTo(startX, cy)
                lineTo(startX + headLength, cy + headLength)
            } else {
                moveTo(startX, cy)
                lineTo(endX, cy)
                moveTo(endX - headLength, cy - headLength)
                lineTo(endX, cy)
                lineTo(endX - headLength, cy + headLength)
            }
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(
                width = strokePx,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round
            )
        )
    }
}

@Composable
private fun SwipeablePosterCard(
    item: DiscoverCardItem,
    ratingSource: DiscoverRatingSource,
    isDark: Boolean,
    programmaticSwipe: SwipeDirection?,
    onDragProgressChanged: (Float) -> Unit,
    onSwipeHandled: (SwipeDirection) -> Unit,
    onClick: () -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 115.dp.toPx() }
    val flyOutDistancePx = with(density) { 540.dp.toPx() }

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var isAnimatingOut by remember { mutableStateOf(false) }

    DisposableEffect(item.mediaKey) {
        onDispose { onDragProgressChanged(0f) }
    }

    fun animateOut(direction: SwipeDirection) {
        if (isAnimatingOut) return
        isAnimatingOut = true
        coroutineScope.launch {
            val targetX = if (direction == SwipeDirection.RIGHT) flyOutDistancePx else -flyOutDistancePx
            offsetX.animateTo(
                targetValue = targetX,
                animationSpec = tween(durationMillis = 220)
            )
            onSwipeHandled(direction)
        }
    }

    LaunchedEffect(programmaticSwipe) {
        if (programmaticSwipe != null) {
            animateOut(programmaticSwipe)
        }
    }

    val swipeProgress = (offsetX.value / swipeThresholdPx).coerceIn(-1f, 1f)
    LaunchedEffect(swipeProgress) {
        onDragProgressChanged(swipeProgress)
    }

    DiscoverPosterCardContent(
        item = item,
        ratingSource = ratingSource,
        isDark = isDark,
        swipeProgress = swipeProgress,
        onClick = if (!isAnimatingOut) onClick else null,
        modifier = Modifier
            .fillMaxSize()
            .offset { IntOffset(offsetX.value.roundToInt(), offsetY.value.roundToInt()) }
            .graphicsLayer {
                rotationZ = (offsetX.value / 30f).coerceIn(-12f, 12f)
            }
            .pointerInput(item.mediaKey) {
                detectDragGestures(
                    onDragEnd = {
                        if (isAnimatingOut) return@detectDragGestures
                        when {
                            offsetX.value >= swipeThresholdPx -> animateOut(SwipeDirection.RIGHT)
                            offsetX.value <= -swipeThresholdPx -> animateOut(SwipeDirection.LEFT)
                            else -> {
                                coroutineScope.launch {
                                    launch {
                                        offsetX.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                    launch {
                                        offsetY.animateTo(
                                            0f,
                                            spring(
                                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                                stiffness = Spring.StiffnessMedium
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (!isAnimatingOut) {
                            coroutineScope.launch {
                                launch { offsetX.animateTo(0f) }
                                launch { offsetY.animateTo(0f) }
                            }
                        }
                    },
                    onDrag = { change, dragAmount ->
                        if (isAnimatingOut) return@detectDragGestures
                        change.consume()
                        coroutineScope.launch {
                            offsetX.snapTo(offsetX.value + dragAmount.x)
                            offsetY.snapTo((offsetY.value + dragAmount.y * 0.35f).coerceIn(-90f, 90f))
                        }
                    }
                )
            }
    )
}

@Composable
private fun DiscoverPosterCardContent(
    item: DiscoverCardItem,
    ratingSource: DiscoverRatingSource,
    isDark: Boolean,
    swipeProgress: Float,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val cardShape = RoundedCornerShape(22.dp)
    val cardBorderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)

    Box(
        modifier = modifier
            .then(
                if (!isDark) {
                    Modifier.shadow(
                        elevation = 14.dp,
                        shape = cardShape,
                        spotColor = Color.Black.copy(alpha = 0.2f)
                    )
                } else Modifier
            )
            .clip(cardShape)
            .background(if (isDark) Color(0xFF17181E) else Color(0xFFE8E9EF))
            .border(1.dp, cardBorderColor, cardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            error = rememberVectorPainter(Icons.Default.Warning)
        )

        // Subtle top gradient for genre chip legibility
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(100.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.45f),
                            Color.Transparent
                        )
                    )
                )
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(280.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.62f),
                            Color.Black.copy(alpha = 0.94f)
                        )
                    )
                )
        )

        // Top-left Frosted Genre Pills
        val genreResList = remember(item.genreIds) {
            item.genreIds.mapNotNull { resolveGenreNameRes(it) }.distinct().take(3)
        }
        if (genreResList.isNotEmpty()) {
            FlowRow(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                genreResList.forEach { res ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF12141A).copy(alpha = 0.56f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 5.dp)
                    ) {
                        Text(
                            text = stringResource(res),
                            color = Color.White.copy(alpha = 0.94f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }
        }

        if (swipeProgress > 0.08f) {
            val badgeAlpha = ((swipeProgress - 0.08f) / 0.55f).coerceIn(0f, 1f)
            val likeColor = Color(0xFF8AA8E6)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 60.dp, start = 18.dp)
                    .alpha(badgeAlpha)
                    .scale(0.94f + 0.06f * badgeAlpha)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF12141A).copy(alpha = 0.78f))
                    .border(1.dp, likeColor.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = likeColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_like_stamp),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
            }
        } else if (swipeProgress < -0.08f) {
            val badgeAlpha = ((abs(swipeProgress) - 0.08f) / 0.55f).coerceIn(0f, 1f)
            val passColor = Color(0xFFD97373)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 60.dp, end = 18.dp)
                    .alpha(badgeAlpha)
                    .scale(0.94f + 0.06f * badgeAlpha)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF12141A).copy(alpha = 0.78f))
                    .border(1.dp, passColor.copy(alpha = 0.65f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = passColor,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_nope_stamp),
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 1.4.sp
                )
            }
        }

        // Bottom Text & Frosted Rating Pill
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 23.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.3).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(5.dp))

                    val runtimeText = formatRuntime(item.runtimeMinutes)
                    val typeLabel = when (item.mediaType) {
                        MediaType.MOVIE -> stringResource(Res.string.home_movie)
                        MediaType.SERIAL -> stringResource(Res.string.home_serial)
                        MediaType.ANIME -> stringResource(Res.string.home_anime)
                    }
                    val metaParts = buildList {
                        item.director?.takeIf { it.isNotBlank() }?.let {
                            add(stringResource(Res.string.directed_by, it))
                        }
                        if (runtimeText != null) {
                            add(runtimeText)
                        } else {
                            if (item.releaseYear.isNotBlank()) add(item.releaseYear)
                            add(typeLabel)
                        }
                    }

                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" • "),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Sleek Frosted Rating Pill
                val starTint = when {
                    ratingSource == DiscoverRatingSource.OMNI && item.formattedOmniRating != null -> Color(0xFF7B96CC)
                    else -> Color(0xFFE5B84B)
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF14161D).copy(alpha = 0.78f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = starTint,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = item.displayRating,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (ratingSource != DiscoverRatingSource.TMDB && item.formattedOmniRating != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (ratingSource == DiscoverRatingSource.OMNI) {
                                stringResource(Res.string.review_omni_label)
                            } else {
                                "${stringResource(Res.string.review_tmdb_label)} + ${stringResource(Res.string.review_omni_label)}"
                            },
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            val displayOverview = item.overview.ifBlank {
                stringResource(Res.string.synopsis_empty)
            }
            Text(
                text = displayOverview,
                color = Color.White.copy(alpha = 0.74f),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun formatRuntime(runtimeMinutes: Int?): String? {
    if (runtimeMinutes == null || runtimeMinutes <= 0) return null
    val hours = runtimeMinutes / 60
    val mins = runtimeMinutes % 60
    return if (hours > 0) {
        stringResource(Res.string.discover_runtime_hours_minutes, hours, mins)
    } else {
        stringResource(Res.string.discover_runtime_minutes, mins)
    }
}

@Composable
private fun DiscoverDeckSkeleton() {
    val isDark = isSystemInDarkTheme()
    val shimmerBrush = rememberOmniShimmerBrush()
    val secondaryText = if (isDark) Color(0xFF8E93A2) else Color(0xFF666B78)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(22.dp))
            .background(shimmerBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(if (isDark) Color(0xFF12141A).copy(alpha = 0.72f) else Color.White.copy(alpha = 0.88f))
                .border(
                    1.dp,
                    if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f),
                    RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            CircularProgressIndicator(
                color = MaterialTheme.colorScheme.primary,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(28.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(Res.string.discover_loading_deck),
                color = if (isDark) Color.White.copy(alpha = 0.9f) else secondaryText,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}

@Composable
private fun DiscoverEmptyOrErrorState(
    title: String,
    subtitle: String,
    primaryButtonText: String,
    onPrimaryClick: () -> Unit,
    secondaryButtonText: String,
    onSecondaryClick: () -> Unit,
    partialCount: Int,
    onShowPartialClick: (() -> Unit)?
) {
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) Color(0xFF17181D) else Color.White
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF8E93A2) else Color(0xFF666B78)
    val primary = MaterialTheme.colorScheme.primary
    val accent = if (isDark) Color(0xFF7B96CC) else primary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(22.dp))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(accent.copy(alpha = 0.12f))
                .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(16.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(28.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            color = onBgColor,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = subtitle,
            color = secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(22.dp))
        Button(
            onClick = onPrimaryClick,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = primary, contentColor = Color.White)
        ) {
            Text(text = primaryButtonText, fontWeight = FontWeight.SemiBold)
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSecondaryClick,
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, borderColor)
        ) {
            Text(text = secondaryButtonText, color = onBgColor.copy(alpha = 0.85f), fontWeight = FontWeight.Medium)
        }
        if (onShowPartialClick != null && partialCount > 0) {
            Spacer(modifier = Modifier.height(10.dp))
            TextButton(onClick = onShowPartialClick) {
                Text(
                    text = stringResource(Res.string.discover_show_partial_matches, partialCount),
                    color = accent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun DiscoverMatchedContent(
    state: DiscoverState,
    onEvent: (DiscoverEvent) -> Unit,
    onCardClick: (DiscoverCardItem) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF101114) else Color(0xFFFAFAFA)
    val cardBg = if (isDark) Color(0xFF17181D) else Color.White
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF8E93A2) else Color(0xFF666B78)
    val primary = MaterialTheme.colorScheme.primary
    val accent = if (isDark) Color(0xFF7B96CC) else primary

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            // Minimalist Matched Pill Badge
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            Res.string.discover_matched_badge,
                            state.likedItems.size,
                            state.targetLikesCount
                        ),
                        color = accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(Res.string.discover_matched_title),
                color = onBgColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.5).sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(Res.string.discover_matched_subtitle),
                color = secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Random Winner Picker Button
            if (state.likedItems.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(cardBg)
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                        .clickable { onEvent(DiscoverEvent.OnSurpriseMeClicked) }
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(Res.string.discover_surprise_me),
                        color = accent,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
            }

            // 3 Picked Cards
            state.likedItems.forEach { item ->
                val isWinner = state.highlightedWinnerId == item.id
                val isAddedToPlan = item.id in state.addedToPlanIds
                val isAddingToPlan = item.id in state.addingToPlanIds

                val cardBorderColor by animateColorAsState(
                    if (isWinner) accent else borderColor,
                    label = "matchedCardBorder"
                )
                val scale by animateFloatAsState(
                    if (isWinner) 1.012f else 1f,
                    label = "matchedCardScale"
                )

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                        .then(
                            if (!isDark) {
                                Modifier.shadow(
                                    elevation = if (isWinner) 8.dp else 3.dp,
                                    shape = RoundedCornerShape(18.dp),
                                    spotColor = if (isWinner) accent.copy(alpha = 0.25f) else Color.Black.copy(alpha = 0.08f)
                                )
                            } else Modifier
                        )
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(
                            width = if (isWinner) 1.5.dp else 1.dp,
                            color = cardBorderColor,
                            shape = RoundedCornerShape(18.dp)
                        )
                        .clickable { onCardClick(item) }
                        .padding(14.dp)
                ) {
                    if (isWinner) {
                        Row(
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(accent.copy(alpha = 0.14f))
                                .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(Res.string.discover_winner_badge),
                                color = accent,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        AsyncImage(
                            model = item.posterUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(88.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(12.dp)),
                            error = rememberVectorPainter(Icons.Default.Warning)
                        )

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = onBgColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(4.dp))

                            val runtime = formatRuntime(item.runtimeMinutes)
                            val meta = buildList {
                                if (item.releaseYear.isNotBlank()) add(item.releaseYear)
                                if (runtime != null) add(runtime)
                                item.director?.takeIf { it.isNotBlank() }?.let { add(it) }
                            }
                            if (meta.isNotEmpty()) {
                                Text(
                                    text = meta.joinToString(" • "),
                                    color = secondaryText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }

                            // Clean Rating Chips
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(if (isDark) Color(0xFF1F2128) else Color(0xFFF3F4F8))
                                        .border(0.8.dp, borderColor, RoundedCornerShape(8.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFE5B84B),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${item.formattedTmdbRating} ${stringResource(Res.string.review_tmdb_label)}",
                                        color = onBgColor,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }

                                if (item.formattedOmniRating != null) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(accent.copy(alpha = 0.14f))
                                            .border(0.8.dp, accent.copy(alpha = 0.3f), RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = accent,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${item.formattedOmniRating} ${stringResource(Res.string.review_omni_label)}",
                                            color = onBgColor,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val genreBadges = item.genreIds.mapNotNull { resolveGenreNameRes(it) }.distinct().take(2)
                            if (genreBadges.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    genreBadges.forEach { res ->
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(
                                                    if (isDark) Color(0xFF1F2128) else Color(0xFFF3F4F8)
                                                )
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        ) {
                                            Text(
                                                text = stringResource(res),
                                                color = secondaryText,
                                                fontSize = 11.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (item.overview.isNotBlank()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = item.overview,
                            color = secondaryText,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onEvent(DiscoverEvent.OnAddToPlanToWatch(item)) },
                            enabled = !isAddedToPlan && !isAddingToPlan,
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isAddedToPlan) accent else borderColor
                            )
                        ) {
                            if (isAddingToPlan) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = accent
                                )
                            } else {
                                Icon(
                                    imageVector = if (isAddedToPlan) Icons.Default.Check else Icons.Default.TurnedInNot,
                                    contentDescription = null,
                                    tint = if (isAddedToPlan) accent else onBgColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (isAddedToPlan) Res.string.discover_added_to_plan else Res.string.discover_add_to_plan
                                    ),
                                    color = if (isAddedToPlan) accent else onBgColor.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Button(
                            onClick = { onCardClick(item) },
                            modifier = Modifier.weight(1f).height(40.dp),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = primary,
                                contentColor = Color.White
                            )
                        ) {
                            Text(
                                text = stringResource(Res.string.discover_open_details),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Bottom Actions: Change Filters & Swipe Again
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(bgColor)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onEvent(DiscoverEvent.OnBackToSetup) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = onBgColor.copy(alpha = 0.85f),
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_change_filters),
                    color = onBgColor.copy(alpha = 0.85f),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = { onEvent(DiscoverEvent.OnSwipeAgain) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = primary,
                    contentColor = Color.White
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_swipe_again),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
