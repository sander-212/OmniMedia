@file:OptIn(ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.discover.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.TurnedInNot
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.material3.MaterialTheme
import dev.sander212.omnimedia.core.ui.utils.mapErrorMessage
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
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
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
import dev.sander212.omnimedia.features.party.presentation.PartyModeScreen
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

private val AccentIndigo = Color(0xFF4C68A6)
private val AccentDeepBlue = Color(0xFF3A5387)
private val AccentEmerald: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFF34D399) else Color(0xFF047857)
private val AccentRose: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFFF87171) else Color(0xFFD92D4B)
private val AccentGold: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFBBF24) else Color(0xFFB45309)

class DiscoverScreen(
    private val sessionKey: String = ""
) : Screen {
    override val key: cafe.adriel.voyager.core.screen.ScreenKey
        get() = "tab_discover_$sessionKey"

    @Composable
    override fun Content() {
        RenderContent(isActiveTab = true)
    }

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    fun RenderContent(isActiveTab: Boolean) {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<DiscoverScreenModel>()
        val state by screenModel.state.collectAsState()

        BackHandler(enabled = isActiveTab && !navigator.canPop && state.stage != DiscoverStage.SETUP) {
            screenModel.onEvent(DiscoverEvent.OnBackToSetup)
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF0D0E13) else Color(0xFFF5F6FA)
        var swipeDragProgress by remember { mutableStateOf(0f) }

        LaunchedEffect(state.stage) {
            if (state.stage != DiscoverStage.SWIPING) {
                swipeDragProgress = 0f
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            DiscoverAmbientBackdrop(
                stage = state.stage,
                dragProgress = swipeDragProgress,
                isDark = isDark
            )

            AnimatedContent(
                targetState = state.stage,
                transitionSpec = {
                    fadeIn(tween(260)) togetherWith fadeOut(tween(180))
                },
                label = "discoverStageTransition"
            ) { stage ->
                when (stage) {
                    DiscoverStage.SETUP -> {
                        DiscoverSetupContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onPartyModeClick = {
                                navigator.push(PartyModeScreen())
                            }
                        )
                    }

                    DiscoverStage.SWIPING -> {
                        DiscoverSwipingContent(
                            state = state,
                            dragProgress = swipeDragProgress,
                            onDragProgressChanged = { swipeDragProgress = it },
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
private fun DiscoverAmbientBackdrop(
    stage: DiscoverStage,
    dragProgress: Float,
    isDark: Boolean
) {
    val leftGlowAlpha = if (stage == DiscoverStage.SWIPING) (-dragProgress).coerceIn(0f, 1f) else 0f
    val rightGlowAlpha = if (stage == DiscoverStage.SWIPING) dragProgress.coerceIn(0f, 1f) else 0f
    val emeraldGlow = AccentEmerald
    val roseGlow = AccentRose

    Canvas(modifier = Modifier.fillMaxSize()) {
        val topLeftCenter = Offset(size.width * 0.14f, size.height * 0.08f)
        val topRightCenter = Offset(size.width * 0.90f, size.height * 0.22f)
        val bottomCenter = Offset(size.width * 0.50f, size.height * 0.88f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentIndigo.copy(alpha = if (isDark) 0.22f else 0.11f),
                    Color.Transparent
                ),
                center = topLeftCenter,
                radius = size.width * 0.72f
            ),
            center = topLeftCenter,
            radius = size.width * 0.72f
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    AccentDeepBlue.copy(alpha = if (isDark) 0.22f else 0.10f),
                    Color.Transparent
                ),
                center = topRightCenter,
                radius = size.width * 0.65f
            ),
            center = topRightCenter,
            radius = size.width * 0.65f
        )

        val reactiveAlpha = when {
            rightGlowAlpha > 0.03f -> (if (isDark) 0.22f else 0.14f) * rightGlowAlpha
            leftGlowAlpha > 0.03f -> (if (isDark) 0.20f else 0.13f) * leftGlowAlpha
            stage == DiscoverStage.MATCHED -> if (isDark) 0.14f else 0.07f
            else -> if (isDark) 0.12f else 0.06f
        }
        val reactiveColor = when {
            rightGlowAlpha > 0.03f -> emeraldGlow
            leftGlowAlpha > 0.03f -> roseGlow
            stage == DiscoverStage.MATCHED -> emeraldGlow
            else -> AccentIndigo
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    reactiveColor.copy(alpha = reactiveAlpha),
                    Color.Transparent
                ),
                center = bottomCenter,
                radius = size.width * 0.75f
            ),
            center = bottomCenter,
            radius = size.width * 0.75f
        )
    }
}

@Composable
private fun DiscoverSetupContent(
    state: DiscoverState,
    onEvent: (DiscoverEvent) -> Unit,
    onPartyModeClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) Color(0xFF151720).copy(alpha = 0.92f) else Color(0xFFFFFFFF).copy(alpha = 0.96f)
    val trackBg = if (isDark) Color(0xFF1B1E2A) else Color(0xFFEEF0F6)
    val chipBg = if (isDark) Color(0xFF1B1D28) else Color(0xFFF6F7FB)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.06f)
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val primaryGradient = Brush.horizontalGradient(listOf(AccentIndigo, AccentDeepBlue))
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    LaunchedEffect(scrollState.isScrollInProgress) {
        if (scrollState.isScrollInProgress) {
            focusManager.clearFocus()
            keyboardController?.hide()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                    }
                )
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 18.dp, end = 18.dp, top = statusBarTop + 14.dp, bottom = 98.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Top Header Row: Discovery + Prominent Party Mode Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.discover_title),
                    color = onBgColor,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.6).sp
                )

                PartyModeEntryPill(
                    isDark = isDark,
                    onClick = onPartyModeClick
                )
            }

            // Hero Summary Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (!isDark) {
                            Modifier.shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(22.dp),
                                spotColor = AccentIndigo.copy(alpha = 0.14f)
                            )
                        } else Modifier
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (isDark) {
                                listOf(Color(0xFF182030), Color(0xFF131824))
                            } else {
                                listOf(Color(0xFFFFFFFF), Color(0xFFF1F3FA))
                            }
                        )
                    )
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            colors = listOf(
                                AccentIndigo.copy(alpha = 0.45f),
                                AccentDeepBlue.copy(alpha = 0.30f),
                                borderColor
                            )
                        ),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(primaryGradient),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(Res.string.discover_subtitle),
                            color = secondaryText,
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }

                    if (state.hasActiveFilters) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(AccentRose.copy(alpha = if (isDark) 0.16f else 0.12f))
                                .border(1.dp, AccentRose.copy(alpha = 0.4f), RoundedCornerShape(50))
                                .clickable { onEvent(DiscoverEvent.OnResetFilters) }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = AccentRose,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(Res.string.filter_reset),
                                color = AccentRose,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Active Filter Summary Pills
                val catLabel = when (state.categoryIndex) {
                    1 -> stringResource(Res.string.cat_movies)
                    2 -> stringResource(Res.string.cat_series)
                    3 -> stringResource(Res.string.cat_anime)
                    else -> stringResource(Res.string.cat_all)
                }
                val ratingSourceLabel = when (state.ratingSource) {
                    DiscoverRatingSource.TMDB -> stringResource(Res.string.discover_rating_source_tmdb)
                    DiscoverRatingSource.OMNI -> stringResource(Res.string.discover_rating_source_omni)
                    DiscoverRatingSource.COMBINED -> stringResource(Res.string.discover_rating_source_combined)
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    HeroSummaryPill(text = catLabel, accent = AccentIndigo, isDark = isDark)
                    if (state.selectedGenres.isNotEmpty()) {
                        HeroSummaryPill(
                            text = "${state.selectedGenres.size} / ${DiscoverScreenModel.MAX_GENRES}",
                            accent = AccentIndigo,
                            isDark = isDark
                        )
                    }
                    HeroSummaryPill(
                        text = if (state.minRating > 0.0) "$ratingSourceLabel ★ ${state.minRating}+" else ratingSourceLabel,
                        accent = AccentGold,
                        isDark = isDark
                    )
                    if (state.exactYear.length == 4) {
                        HeroSummaryPill(text = state.exactYear, accent = AccentEmerald, isDark = isDark)
                    } else if (state.selectedDecades.isNotEmpty()) {
                        HeroSummaryPill(
                            text = state.selectedDecades.sorted().joinToString(", ") { "${it}s" },
                            accent = AccentEmerald,
                            isDark = isDark
                        )
                    }
                }
            }

            // Bento Card 1: Category Selector
            SetupBentoCard(cardBg = cardBg, borderColor = borderColor, isDark = isDark) {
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
                    borderColor = borderColor,
                    onBgColor = onBgColor,
                    onSelect = { onEvent(DiscoverEvent.OnCategorySelected(it)) }
                )
            }

            // Bento Card 2: Favorite Genres (up to 5) with Tinted-Glass Colored Chips
            SetupBentoCard(cardBg = cardBg, borderColor = borderColor, isDark = isDark) {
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
                                .clip(RoundedCornerShape(50))
                                .background(AccentIndigo.copy(alpha = if (isDark) 0.18f else 0.10f))
                                .border(1.dp, AccentIndigo.copy(alpha = 0.42f), RoundedCornerShape(50))
                                .clickable { onEvent(DiscoverEvent.OnApplyProfileGenres) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Favorite,
                                contentDescription = null,
                                tint = AccentIndigo,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(Res.string.discover_use_profile_genres),
                                color = if (isDark) Color(0xFF8AA8E6) else AccentIndigo,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.discover_genres_hint),
                    color = secondaryText.copy(alpha = 0.85f),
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
                        TintedGenreChip(
                            text = stringResource(genre.nameRes),
                            genreColor = genre.color,
                            isSelected = isSelected,
                            isDisabled = isDisabled,
                            isDark = isDark,
                            unselectedBg = chipBg,
                            borderColor = borderColor,
                            onBgColor = onBgColor,
                            onClick = { onEvent(DiscoverEvent.OnToggleGenre(genre.id)) }
                        )
                    }
                }
            }

            // Bento Card 3: Rating Source & Minimum Rating
            SetupBentoCard(cardBg = cardBg, borderColor = borderColor, isDark = isDark) {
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
                    borderColor = borderColor,
                    onBgColor = onBgColor,
                    onSelect = { onEvent(DiscoverEvent.OnRatingSourceSelected(it)) }
                )

                Spacer(modifier = Modifier.height(16.dp))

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
                            accentColor = if (threshold > 0.0) AccentGold else AccentIndigo,
                            isDark = isDark,
                            unselectedBg = chipBg,
                            onBgColor = onBgColor,
                            borderColor = borderColor,
                            onClick = { onEvent(DiscoverEvent.OnMinRatingSelected(threshold)) }
                        )
                    }
                }
            }

            // Bento Card 4: Release Period & Library Exclusion
            SetupBentoCard(cardBg = cardBg, borderColor = borderColor, isDark = isDark) {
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
                            accentColor = AccentIndigo,
                            isDark = isDark,
                            unselectedBg = chipBg,
                            onBgColor = onBgColor,
                            borderColor = borderColor,
                            onClick = { onEvent(DiscoverEvent.OnToggleDecade(decade)) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                var isYearFocused by remember { mutableStateOf(false) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(trackBg)
                        .border(
                            width = if (isYearFocused) 1.2.dp else 1.dp,
                            color = if (isYearFocused) AccentIndigo else borderColor,
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (state.exactYear.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.filter_exact_year_hint),
                                color = secondaryText.copy(alpha = 0.72f),
                                fontSize = 13.sp
                            )
                        }
                        OmniBasicTextField(
                            value = state.exactYear,
                            onValueChange = { next ->
                                onEvent(DiscoverEvent.OnExactYearChanged(next))
                                if (next.length == 4 && state.exactYear.length < 4) {
                                    focusManager.clearFocus()
                                    keyboardController?.hide()
                                }
                            },
                            valueFilter = { s -> s.filter { char -> char.isDigit() }.take(4) },
                            textStyle = TextStyle(color = onBgColor, fontSize = 14.sp),
                            cursorBrush = SolidColor(AccentIndigo),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Number,
                                imeAction = ImeAction.Done
                            ),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isYearFocused = it.isFocused }
                        )
                    }
                    if (state.exactYear.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .clickable { onEvent(DiscoverEvent.OnExactYearChanged("")) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = null,
                                tint = secondaryText,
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
                                .background(AccentIndigo)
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

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(trackBg)
                        .border(1.dp, borderColor, RoundedCornerShape(14.dp))
                        .clickable { onEvent(DiscoverEvent.OnToggleExcludeLibrary(!state.excludeLibraryItems)) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = stringResource(Res.string.discover_hide_library_title),
                            color = onBgColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(Res.string.discover_hide_library_subtitle),
                            color = secondaryText,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                    Switch(
                        checked = state.excludeLibraryItems,
                        onCheckedChange = { onEvent(DiscoverEvent.OnToggleExcludeLibrary(it)) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = AccentIndigo
                        )
                    )
                }
            }
        }

        // Sticky Gradient Launch Button Overlay
        val fadeColor = if (isDark) Color(0xFF0D0E13) else Color(0xFFF5F6FA)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            fadeColor.copy(alpha = 0f),
                            fadeColor.copy(alpha = 0.92f),
                            fadeColor
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = RoundedCornerShape(18.dp),
                        spotColor = AccentDeepBlue.copy(alpha = 0.45f)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .background(primaryGradient)
                    .clickable { onEvent(DiscoverEvent.OnStartSwiping) }
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Explore,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(Res.string.discover_start_button),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.2.sp
                )
            }
        }
    }
}

@Composable
private fun PartyModeEntryPill(
    isDark: Boolean,
    onClick: () -> Unit
) {
    val pillShape = RoundedCornerShape(50)
    val bgBrush = if (isDark) {
        Brush.horizontalGradient(
            listOf(
                Color(0xFF1A2036),
                Color(0xFF15192A)
            )
        )
    } else {
        Brush.horizontalGradient(
            listOf(
                Color(0xFFEDF1FB),
                Color(0xFFE3EAF9)
            )
        )
    }
    val borderBrush = Brush.horizontalGradient(
        listOf(
            Color(0xFF7591D1).copy(alpha = if (isDark) 0.85f else 0.70f),
            AccentIndigo.copy(alpha = if (isDark) 0.65f else 0.55f)
        )
    )
    val iconColor = if (isDark) Color(0xFF8AA8E6) else AccentIndigo
    val textColor = if (isDark) Color.White else Color(0xFF1A2236)

    Row(
        modifier = Modifier
            .shadow(
                elevation = if (isDark) 8.dp else 6.dp,
                shape = pillShape,
                spotColor = AccentIndigo.copy(alpha = if (isDark) 0.45f else 0.25f)
            )
            .clip(pillShape)
            .background(bgBrush)
            .border(1.3.dp, borderBrush, pillShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Groups,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(17.dp)
        )
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = stringResource(Res.string.party_mode_title),
            color = textColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.2.sp
        )
    }
}

@Composable
private fun HeroSummaryPill(
    text: String,
    accent: Color,
    isDark: Boolean
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(accent.copy(alpha = if (isDark) 0.16f else 0.11f))
            .border(0.8.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(50))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(accent)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            color = if (isDark) Color.White.copy(alpha = 0.9f) else Color(0xFF1F2430),
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SetupBentoCard(
    cardBg: Color,
    borderColor: Color,
    isDark: Boolean,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (!isDark) {
                    Modifier.shadow(
                        elevation = 4.dp,
                        shape = RoundedCornerShape(20.dp),
                        spotColor = Color.Black.copy(alpha = 0.06f)
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .padding(16.dp),
        content = content
    )
}

@Composable
private fun SetupSectionHeader(title: String, secondaryText: Color) {
    Text(
        text = title,
        color = secondaryText,
        fontSize = 11.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.9.sp
    )
}

@Composable
private fun <T> DiscoverSegmentedControl(
    options: List<Pair<T, String>>,
    selectedOption: T,
    trackColor: Color,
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
            val pillAlpha by animateFloatAsState(
                targetValue = if (isSelected) 1f else 0f,
                animationSpec = tween(180),
                label = "segmentPillAlpha"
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
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                AccentIndigo.copy(alpha = pillAlpha),
                                AccentDeepBlue.copy(alpha = pillAlpha)
                            )
                        )
                    )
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
private fun TintedGenreChip(
    text: String,
    genreColor: Color,
    isSelected: Boolean,
    isDisabled: Boolean,
    isDark: Boolean,
    unselectedBg: Color,
    borderColor: Color,
    onBgColor: Color,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (isSelected) {
            genreColor.copy(alpha = if (isDark) 0.24f else 0.15f)
        } else {
            unselectedBg
        },
        animationSpec = tween(170),
        label = "genreChipBg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (isSelected) genreColor else borderColor,
        animationSpec = tween(170),
        label = "genreChipBorder"
    )
    val textColor = when {
        isSelected && isDark -> Color.White
        isSelected -> onBgColor
        else -> onBgColor.copy(alpha = 0.85f)
    }

    Row(
        modifier = Modifier
            .alpha(if (isDisabled) 0.40f else 1f)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (isSelected) 1.2.dp else 1.dp, chipBorder, RoundedCornerShape(12.dp))
            .clickable(enabled = !isDisabled || isSelected, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(genreColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(10.dp)
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(genreColor)
            )
        }
        Spacer(modifier = Modifier.width(7.dp))
        Text(
            text = text,
            color = textColor,
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun DiscoverOptionChip(
    text: String,
    isSelected: Boolean,
    accentColor: Color,
    isDark: Boolean,
    unselectedBg: Color,
    onBgColor: Color,
    borderColor: Color,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (isSelected) {
            accentColor.copy(alpha = if (isDark) 0.24f else 0.16f)
        } else {
            unselectedBg
        },
        animationSpec = tween(160),
        label = "optChipBg"
    )
    val chipBorder by animateColorAsState(
        targetValue = if (isSelected) accentColor else borderColor,
        animationSpec = tween(160),
        label = "optChipBorder"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .border(if (isSelected) 1.2.dp else 1.dp, chipBorder, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 8.dp)
    ) {
        Text(
            text = text,
            color = if (isSelected) (if (isDark) Color.White else onBgColor) else onBgColor.copy(alpha = 0.85f),
            fontSize = 13.sp,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
        )
    }
}

@Composable
private fun DiscoverSwipingContent(
    state: DiscoverState,
    dragProgress: Float,
    onDragProgressChanged: (Float) -> Unit,
    onEvent: (DiscoverEvent) -> Unit,
    onCardClick: (DiscoverCardItem) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val surfaceBg = if (isDark) Color(0xFF161822).copy(alpha = 0.90f) else Color.White.copy(alpha = 0.94f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val accentBlue = if (isDark) Color(0xFF8AA8E6) else AccentIndigo

    var pendingSwipeDirection by remember { mutableStateOf<SwipeDirection?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 14.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(AccentIndigo, AccentDeepBlue)))
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(Res.string.discover_title),
                    color = onBgColor,
                    fontSize = 26.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Match progress capsule with gradient pills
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
                        Box(
                            modifier = Modifier
                                .width(14.dp)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(
                                    if (filled) {
                                        Brush.horizontalGradient(listOf(AccentIndigo, AccentEmerald))
                                    } else {
                                        Brush.horizontalGradient(
                                            listOf(
                                                onBgColor.copy(alpha = 0.14f),
                                                onBgColor.copy(alpha = 0.14f)
                                            )
                                        )
                                    }
                                )
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(
                            Res.string.discover_matches_progress,
                            state.likedItems.size,
                            state.targetLikesCount
                        ),
                        color = onBgColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                // Filter Setup Trigger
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
                        tint = accentBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        // Main 3-Card Layered Stack
        val currentCard = state.currentCard
        val nextCard = state.nextCard
        val thirdCard = state.deck.getOrNull(state.currentIndex + 2)
        val pullLift = abs(dragProgress).coerceIn(0f, 1f)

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
                        subtitle = mapErrorMessage(state.error),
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
                    if (thirdCard != null) {
                        key("third_${thirdCard.mediaKey}") {
                            DiscoverPosterCardContent(
                                item = thirdCard,
                                ratingSource = state.ratingSource,
                                isDark = isDark,
                                swipeProgress = 0f,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer {
                                        val s = 0.89f + 0.05f * pullLift
                                        scaleX = s
                                        scaleY = s
                                        translationY = (28f - 14f * pullLift).dp.toPx()
                                        alpha = 0.42f + 0.25f * pullLift
                                    }
                            )
                        }
                    }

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
                                        val s = 0.945f + 0.055f * pullLift
                                        scaleX = s
                                        scaleY = s
                                        translationY = (14f - 14f * pullLift).dp.toPx()
                                        alpha = 0.78f + 0.22f * pullLift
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
                            onDragProgressChanged = onDragProgressChanged,
                            onSwipeHandled = { dir ->
                                pendingSwipeDirection = null
                                onDragProgressChanged(0f)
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

        // Floating Glass Control Dock
        val controlsEnabled = currentCard != null && pendingSwipeDirection == null && !state.isLoadingDeck
        CinematicSwipeDock(
            controlsEnabled = controlsEnabled,
            dragProgress = if (controlsEnabled) dragProgress else 0f,
            likedCount = state.likedItems.size,
            targetLikesCount = state.targetLikesCount,
            isDark = isDark,
            surfaceBg = surfaceBg,
            borderColor = borderColor,
            onBgColor = onBgColor,
            secondaryText = secondaryText,
            onPassClick = { pendingSwipeDirection = SwipeDirection.LEFT },
            onLikeClick = { pendingSwipeDirection = SwipeDirection.RIGHT }
        )
    }
}

@Composable
private fun CinematicSwipeDock(
    controlsEnabled: Boolean,
    dragProgress: Float,
    likedCount: Int,
    targetLikesCount: Int,
    isDark: Boolean,
    surfaceBg: Color,
    borderColor: Color,
    onBgColor: Color,
    secondaryText: Color,
    onPassClick: () -> Unit,
    onLikeClick: () -> Unit
) {
    val leftPull = (-dragProgress).coerceIn(0f, 1f)
    val rightPull = dragProgress.coerceIn(0f, 1f)
    val likeAccent = AccentEmerald

    val leftScale by animateFloatAsState(
        targetValue = 1f + 0.14f * leftPull,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dockLeftScale"
    )
    val rightScale by animateFloatAsState(
        targetValue = 1f + 0.14f * rightPull,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dockRightScale"
    )

    val leftTint by animateColorAsState(
        targetValue = when {
            !controlsEnabled -> secondaryText.copy(alpha = 0.35f)
            leftPull > 0.1f -> Color.White
            else -> AccentRose
        },
        animationSpec = tween(140),
        label = "dockLeftTint"
    )
    val rightTint by animateColorAsState(
        targetValue = when {
            !controlsEnabled -> secondaryText.copy(alpha = 0.35f)
            rightPull > 0.1f -> Color.White
            else -> likeAccent
        },
        animationSpec = tween(140),
        label = "dockRightTint"
    )

    val leftFill by animateColorAsState(
        targetValue = if (leftPull > 0.12f) {
            AccentRose.copy(alpha = 0.35f + 0.55f * leftPull)
        } else {
            AccentRose.copy(alpha = if (isDark) 0.12f else 0.10f)
        },
        animationSpec = tween(140),
        label = "dockLeftFill"
    )
    val rightFill by animateColorAsState(
        targetValue = if (rightPull > 0.12f) {
            likeAccent.copy(alpha = 0.35f + 0.55f * rightPull)
        } else {
            likeAccent.copy(alpha = if (isDark) 0.12f else 0.10f)
        },
        animationSpec = tween(140),
        label = "dockRightFill"
    )

    val dockShape = RoundedCornerShape(30.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 18.dp, bottom = 14.dp)
            .then(
                if (!isDark) {
                    Modifier.shadow(
                        elevation = 10.dp,
                        shape = dockShape,
                        spotColor = Color.Black.copy(alpha = 0.10f)
                    )
                } else Modifier
            )
            .clip(dockShape)
            .background(surfaceBg)
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        AccentRose.copy(alpha = 0.25f + 0.5f * leftPull),
                        borderColor,
                        likeAccent.copy(alpha = 0.25f + 0.5f * rightPull)
                    )
                ),
                shape = dockShape
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Pass Circle
        Box(
            modifier = Modifier
                .size(54.dp)
                .scale(leftScale)
                .alpha(1f - 0.35f * rightPull)
                .clip(CircleShape)
                .background(leftFill)
                .border(1.2.dp, AccentRose.copy(alpha = if (leftPull > 0.1f) 0.9f else 0.45f), CircleShape)
                .clickable(enabled = controlsEnabled, onClick = onPassClick),
            contentAlignment = Alignment.Center
        ) {
            MinimalArrowIcon(
                pointLeft = true,
                color = leftTint,
                modifier = Modifier.width(24.dp).height(15.dp)
            )
        }

        // Center Status: ‹ Swipe it › + Glowing Slots
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "‹ ${stringResource(Res.string.discover_swipe_it)} ›",
                color = if (isDark) Color(0xFFC7CEDE) else Color(0xFF2D3342),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(targetLikesCount) { idx ->
                    val filled = idx < likedCount
                    Box(
                        modifier = Modifier
                            .size(width = if (filled) 16.dp else 7.dp, height = 5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(
                                if (filled) {
                                    Brush.horizontalGradient(listOf(AccentIndigo, AccentEmerald))
                                } else {
                                    Brush.horizontalGradient(
                                        listOf(
                                            onBgColor.copy(alpha = 0.16f),
                                            onBgColor.copy(alpha = 0.16f)
                                        )
                                    )
                                }
                            )
                    )
                }
            }
        }

        // Right Like Circle
        Box(
            modifier = Modifier
                .size(54.dp)
                .scale(rightScale)
                .alpha(1f - 0.35f * leftPull)
                .clip(CircleShape)
                .background(rightFill)
                .border(1.2.dp, likeAccent.copy(alpha = if (rightPull > 0.1f) 0.9f else 0.45f), CircleShape)
                .clickable(enabled = controlsEnabled, onClick = onLikeClick),
            contentAlignment = Alignment.Center
        ) {
            MinimalArrowIcon(
                pointLeft = false,
                color = rightTint,
                modifier = Modifier.width(24.dp).height(15.dp)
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
        val strokePx = 2.dp.toPx()
        val cy = size.height / 2f
        val startX = size.width * 0.10f
        val endX = size.width * 0.90f
        val headLength = size.height * 0.36f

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
    val swipeThresholdPx = with(density) { 80.dp.toPx() }
    val flickMinDistancePx = with(density) { 52.dp.toPx() }
    val flickStepThresholdPx = with(density) { 12.dp.toPx() }
    val flyOutDistancePx = with(density) { 540.dp.toPx() }

    val offsetX = remember { Animatable(0f) }
    val offsetY = remember { Animatable(0f) }
    var isAnimatingOut by remember { mutableStateOf(false) }
    var lastDragDx by remember { mutableStateOf(0f) }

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
                        val isRightSwipe = offsetX.value >= swipeThresholdPx ||
                            (offsetX.value >= flickMinDistancePx && lastDragDx >= flickStepThresholdPx)
                        val isLeftSwipe = offsetX.value <= -swipeThresholdPx ||
                            (offsetX.value <= -flickMinDistancePx && lastDragDx <= -flickStepThresholdPx)
                        lastDragDx = 0f
                        when {
                            isRightSwipe -> animateOut(SwipeDirection.RIGHT)
                            isLeftSwipe -> animateOut(SwipeDirection.LEFT)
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
                        change.consume()
                        if (isAnimatingOut) return@detectDragGestures
                        lastDragDx = dragAmount.x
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
    val cardShape = RoundedCornerShape(24.dp)
    val cardBorderColor = when {
        swipeProgress > 0.15f -> AccentEmerald.copy(alpha = 0.55f * swipeProgress)
        swipeProgress < -0.15f -> AccentRose.copy(alpha = 0.55f * abs(swipeProgress))
        isDark -> Color.White.copy(alpha = 0.11f)
        else -> Color.Black.copy(alpha = 0.08f)
    }

    Box(
        modifier = modifier
            .then(
                if (!isDark) {
                    Modifier.shadow(
                        elevation = 16.dp,
                        shape = cardShape,
                        spotColor = AccentIndigo.copy(alpha = 0.22f)
                    )
                } else Modifier
            )
            .clip(cardShape)
            .background(if (isDark) Color(0xFF151720) else Color(0xFFE6E8F0))
            .border(1.2.dp, cardBorderColor, cardShape)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    ) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            error = rememberVectorPainter(Icons.Default.Warning)
        )

        // Top Scrim Gradient for badges
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(105.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.52f),
                            Color.Transparent
                        )
                    )
                )
        )

        // Rich Bottom Scrim Gradient
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(295.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFF0A0B10).copy(alpha = 0.65f),
                            Color(0xFF0A0B10).copy(alpha = 0.96f)
                        )
                    )
                )
        )

        // Top-Left Genre Pills with Colored Dots + Top-Right Year/Type Badge
        val typeLabel = when (item.mediaType) {
            MediaType.MOVIE -> stringResource(Res.string.home_movie)
            MediaType.SERIAL -> stringResource(Res.string.home_serial)
            MediaType.ANIME -> stringResource(Res.string.home_anime)
        }
        val genreList = remember(item.genreIds) {
            item.genreIds.mapNotNull { id ->
                resolveGenreNameRes(id)?.let { id to it }
            }.distinctBy { it.second }.take(2)
        }

        Row(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = Modifier.weight(1f, fill = false),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                genreList.forEach { (genreId, res) ->
                    val dotColor = resolveGenreColor(genreId)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF0E1016).copy(alpha = 0.64f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(res),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            val yearTypeText = if (item.releaseYear.isNotBlank()) {
                "${item.releaseYear} • $typeLabel"
            } else {
                typeLabel
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0E1016).copy(alpha = 0.64f))
                    .border(0.8.dp, Color.White.copy(alpha = 0.20f), RoundedCornerShape(50))
                    .padding(horizontal = 10.dp, vertical = 5.dp)
            ) {
                Text(
                    text = yearTypeText,
                    color = Color.White.copy(alpha = 0.92f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
            }
        }

        // Frosted Swipe Reaction Badges
        if (swipeProgress > 0.08f) {
            val badgeAlpha = ((swipeProgress - 0.08f) / 0.50f).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(top = 62.dp, start = 18.dp)
                    .alpha(badgeAlpha)
                    .scale(0.92f + 0.08f * badgeAlpha)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF0D1F18).copy(alpha = 0.85f))
                    .border(1.4.dp, AccentEmerald, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_like_stamp),
                    color = AccentEmerald,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
            }
        } else if (swipeProgress < -0.08f) {
            val badgeAlpha = ((abs(swipeProgress) - 0.08f) / 0.50f).coerceIn(0f, 1f)
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 62.dp, end = 18.dp)
                    .alpha(badgeAlpha)
                    .scale(0.92f + 0.08f * badgeAlpha)
                    .clip(RoundedCornerShape(50))
                    .background(Color(0xFF241013).copy(alpha = 0.85f))
                    .border(1.4.dp, AccentRose, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = AccentRose,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_nope_stamp),
                    color = AccentRose,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
            }
        }

        // Bottom Title, Metadata, Rating & Overview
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
                        fontSize = 24.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = (-0.4).sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val runtimeText = formatRuntime(item.runtimeMinutes)
                    val metaParts = buildList {
                        item.director?.takeIf { it.isNotBlank() }?.let {
                            add(stringResource(Res.string.directed_by, it))
                        }
                        if (runtimeText != null) add(runtimeText)
                    }

                    if (metaParts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(5.dp))
                        Text(
                            text = metaParts.joinToString(" • "),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Glowing Frosted Rating Badge
                val badgeAccent = when {
                    ratingSource == DiscoverRatingSource.OMNI && item.formattedOmniRating != null -> AccentIndigo
                    else -> AccentGold
                }

                Column(horizontalAlignment = Alignment.End) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0xFF12141E).copy(alpha = 0.84f))
                            .border(1.dp, badgeAccent.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = badgeAccent,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = item.displayRating,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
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
                            color = Color.White.copy(alpha = 0.72f),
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
                color = Color.White.copy(alpha = 0.76f),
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
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(24.dp))
            .background(shimmerBrush),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(18.dp))
                .background(if (isDark) Color(0xFF12141E).copy(alpha = 0.80f) else Color.White.copy(alpha = 0.90f))
                .border(
                    1.dp,
                    if (isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.06f),
                    RoundedCornerShape(18.dp)
                )
                .padding(horizontal = 24.dp, vertical = 18.dp)
        ) {
            CircularProgressIndicator(
                color = AccentIndigo,
                strokeWidth = 2.5.dp,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = stringResource(Res.string.discover_loading_deck),
                color = if (isDark) Color.White else secondaryText,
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
    val cardBg = if (isDark) Color(0xFF151720) else Color.White
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(24.dp))
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(60.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(Brush.linearGradient(listOf(AccentIndigo, AccentDeepBlue))),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Explore,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = title,
            color = onBgColor,
            fontSize = 20.sp,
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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.horizontalGradient(listOf(AccentIndigo, AccentDeepBlue)))
                .clickable(onClick = onPrimaryClick),
            contentAlignment = Alignment.Center
        ) {
            Text(text = primaryButtonText, color = Color.White, fontWeight = FontWeight.SemiBold)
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
                    color = AccentEmerald,
                    fontWeight = FontWeight.Bold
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
    val fadeColor = if (isDark) Color(0xFF0D0E13) else Color(0xFFF5F6FA)
    val cardBg = if (isDark) Color(0xFF151720).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val primaryGradient = Brush.horizontalGradient(listOf(AccentIndigo, AccentDeepBlue))
    val winnerGradient = Brush.linearGradient(listOf(AccentEmerald, AccentIndigo, AccentDeepBlue))

    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val scrollState = rememberScrollState()
    val cardTopPositions = remember { mutableStateMapOf<String, Float>() }
    val density = LocalDensity.current
    val scrollRevealMarginPx = with(density) { (statusBarTop + 20.dp).toPx() }

    LaunchedEffect(state.highlightedWinnerKey, state.surpriseScrollNonce) {
        val winnerKey = state.highlightedWinnerKey ?: return@LaunchedEffect
        androidx.compose.runtime.withFrameNanos { }
        val targetY = cardTopPositions[winnerKey] ?: return@LaunchedEffect
        val desiredScroll = (targetY - scrollRevealMarginPx)
            .roundToInt()
            .coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(
            value = desiredScroll,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(start = 18.dp, end = 18.dp, top = statusBarTop + 18.dp, bottom = 92.dp)
        ) {
            // Matched Pill Badge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(AccentEmerald.copy(alpha = if (isDark) 0.16f else 0.12f))
                    .border(1.dp, AccentEmerald.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = AccentEmerald,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        Res.string.discover_matched_badge,
                        state.likedItems.size,
                        state.targetLikesCount
                    ),
                    color = AccentEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val likedCount = state.likedItems.size
            val matchedTitle = when (likedCount) {
                1 -> stringResource(Res.string.discover_matched_title_single)
                3 -> stringResource(Res.string.discover_matched_title)
                else -> stringResource(Res.string.discover_matched_title_count, likedCount)
            }
            val matchedSubtitle = when (likedCount) {
                1 -> stringResource(Res.string.discover_matched_subtitle_single)
                3 -> stringResource(Res.string.discover_matched_subtitle)
                else -> stringResource(Res.string.discover_matched_subtitle_count, likedCount)
            }

            Text(
                text = matchedTitle,
                color = onBgColor,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.5).sp
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = matchedSubtitle,
                color = secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Random Winner Picker Gradient Action Card
            if (state.likedItems.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(
                            elevation = 10.dp,
                            shape = RoundedCornerShape(16.dp),
                            spotColor = AccentDeepBlue.copy(alpha = 0.35f)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .background(primaryGradient)
                        .clickable { onEvent(DiscoverEvent.OnSurpriseMeClicked) }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(19.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(Res.string.discover_surprise_me),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
            }

            // Cinema Showcase Cards (#1, #2, #3)
            state.likedItems.forEachIndexed { index, item ->
                val isWinner = state.highlightedWinnerKey == item.mediaKey
                val isAddedToPlan = item.mediaKey in state.addedToPlanKeys
                val isAddingToPlan = item.mediaKey in state.addingToPlanKeys
                val scale by animateFloatAsState(
                    if (isWinner) 1.015f else 1f,
                    label = "matchedCardScale"
                )

                val cardModifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coords ->
                        cardTopPositions[item.mediaKey] = coords.positionInParent().y
                    }
                    .padding(bottom = 14.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .then(
                        if (!isDark) {
                            Modifier.shadow(
                                elevation = if (isWinner) 12.dp else 4.dp,
                                shape = RoundedCornerShape(20.dp),
                                spotColor = if (isWinner) AccentEmerald.copy(alpha = 0.32f) else Color.Black.copy(alpha = 0.08f)
                            )
                        } else Modifier
                    )
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .then(
                        if (isWinner) {
                            Modifier.border(1.8.dp, winnerGradient, RoundedCornerShape(20.dp))
                        } else {
                            Modifier.border(1.dp, borderColor, RoundedCornerShape(20.dp))
                        }
                    )
                    .clickable { onCardClick(item) }
                    .padding(14.dp)

                Column(modifier = cardModifier) {
                    if (isWinner) {
                        Row(
                            modifier = Modifier
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(50))
                                .background(winnerGradient)
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = stringResource(Res.string.discover_winner_badge),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(92.dp)
                                .aspectRatio(2f / 3f)
                                .clip(RoundedCornerShape(14.dp))
                        ) {
                            AsyncImage(
                                model = item.posterUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                error = rememberVectorPainter(Icons.Default.Warning)
                            )
                            // Numbered Pick Badge (#1, #2, #3)
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFF0E1016).copy(alpha = 0.78f))
                                    .border(0.8.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                color = onBgColor,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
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

                            // Rating Chips
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                MatchedRatingPill(
                                    text = "${item.formattedTmdbRating} ${stringResource(Res.string.review_tmdb_label)}",
                                    starColor = AccentGold,
                                    bgColor = AccentGold.copy(alpha = if (isDark) 0.16f else 0.12f),
                                    borderColor = AccentGold.copy(alpha = 0.35f),
                                    textColor = onBgColor
                                )

                                if (item.formattedOmniRating != null) {
                                    MatchedRatingPill(
                                        text = "${item.formattedOmniRating} ${stringResource(Res.string.review_omni_label)}",
                                        starColor = AccentIndigo,
                                        bgColor = AccentIndigo.copy(alpha = if (isDark) 0.18f else 0.12f),
                                        borderColor = AccentIndigo.copy(alpha = 0.38f),
                                        textColor = onBgColor
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            val genreBadges = item.genreIds.mapNotNull { id ->
                                resolveGenreNameRes(id)?.let { id to it }
                            }.distinctBy { it.second }.take(2)
                            if (genreBadges.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    genreBadges.forEach { (genreId, res) ->
                                        val dotColor = resolveGenreColor(genreId)
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (isDark) Color(0xFF1F2230) else Color(0xFFF3F4FA))
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(dotColor)
                                            )
                                            Spacer(modifier = Modifier.width(5.dp))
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
                            modifier = Modifier.weight(1f).height(42.dp),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            border = BorderStroke(
                                1.dp,
                                if (isAddedToPlan) AccentEmerald else borderColor
                            )
                        ) {
                            if (isAddingToPlan) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = AccentIndigo
                                )
                            } else {
                                Icon(
                                    imageVector = if (isAddedToPlan) Icons.Default.Check else Icons.Default.TurnedInNot,
                                    contentDescription = null,
                                    tint = if (isAddedToPlan) AccentEmerald else onBgColor.copy(alpha = 0.85f),
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(
                                        if (isAddedToPlan) Res.string.discover_added_to_plan else Res.string.discover_add_to_plan
                                    ),
                                    color = if (isAddedToPlan) AccentEmerald else onBgColor.copy(alpha = 0.85f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(primaryGradient)
                                .clickable { onCardClick(item) }
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(Res.string.discover_open_details),
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Bottom Sticky Actions
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            fadeColor.copy(alpha = 0f),
                            fadeColor.copy(alpha = 0.94f),
                            fadeColor
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = { onEvent(DiscoverEvent.OnBackToSetup) },
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, borderColor),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = cardBg)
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
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(primaryGradient)
                    .clickable { onEvent(DiscoverEvent.OnSwipeAgain) }
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Refresh,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(17.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_swipe_again),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MatchedRatingPill(
    text: String,
    starColor: Color,
    bgColor: Color,
    borderColor: Color,
    textColor: Color
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(0.8.dp, borderColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Star,
            contentDescription = null,
            tint = starColor,
            modifier = Modifier.size(12.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = text,
            color = textColor,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold
        )
    }
}

private fun resolveGenreColor(genreId: Int): Color {
    return when (genreId) {
        28, 10759 -> Color(0xFFD32F2F)
        12 -> Color(0xFFF57C00)
        16 -> Color(0xFF2E7D32)
        35 -> Color(0xFFF57F17)
        80 -> Color(0xFF1565C0)
        99 -> Color(0xFF6A1B9A)
        18 -> Color(0xFF00838F)
        10751 -> Color(0xFF0277BD)
        14 -> Color(0xFF4527A0)
        36 -> Color(0xFF6D4C41)
        27 -> Color(0xFFE55353)
        10402 -> Color(0xFFC2185B)
        9648 -> Color(0xFF3949AB)
        10749 -> Color(0xFFD84315)
        878, 10765 -> Color(0xFF00897B)
        53 -> Color(0xFF546E7A)
        10752, 10768 -> Color(0xFF558B2F)
        37 -> Color(0xFF8D6E63)
        10762 -> Color(0xFFE91E63)
        else -> AccentIndigo
    }
}
