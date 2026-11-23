package dev.sander212.omnimedia.features.party.presentation.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.features.discover.presentation.resolveGenreNameRes
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.presentation.PartyEvent
import dev.sander212.omnimedia.features.party.presentation.PartyState
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class PartySwipeDir {
    LEFT,
    RIGHT
}

@Composable
internal fun PartySwipingContent(
    state: PartyState,
    dragProgress: Float,
    onDragProgressChanged: (Float) -> Unit,
    onEvent: (PartyEvent) -> Unit,
    onCardClick: (PartyDeckItem) -> Unit,
    onLeaveClick: () -> Unit
) {
    val room = state.room ?: return
    val isDark = isSystemInDarkTheme()
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val surfaceBg = if (isDark) Color(0xFF161822).copy(alpha = 0.92f) else Color.White.copy(alpha = 0.95f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    var pendingSwipeDir by remember { mutableStateOf<PartySwipeDir?>(null) }

    val totalCards = room.deck.size.coerceAtLeast(1)
    val displayCardNum = (state.localCardIndex + 1).coerceAtMost(totalCards)
    val progressRatio by animateFloatAsState(
        targetValue = (state.localCardIndex.toFloat() / totalCards.toFloat()).coerceIn(0f, 1f),
        animationSpec = tween(250),
        label = "partyDeckProgress"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 18.dp)
    ) {
        // Header Row: Back + Room Code Pill + Live Avatars & Counter
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OmniBackButton(
                    onClick = onLeaveClick,
                    size = 38.dp,
                    containerColor = surfaceBg,
                    contentColor = onBgColor,
                    borderColor = borderColor
                )
                Spacer(modifier = Modifier.width(10.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(surfaceBg)
                        .border(1.dp, PartyAccentIndigo.copy(alpha = 0.40f), RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(PartyAccentEmerald)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = room.displayCode,
                        color = onBgColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.8.sp
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Overlapping mini live participant avatars
                Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    state.participants.take(4).forEach { member ->
                        val done = member.isFinishedForRound(room.roundNumber)
                        Box {
                            PartyAvatarCircle(
                                uid = member.uid,
                                username = member.username,
                                avatarUrl = member.avatarUrl,
                                size = 28.dp,
                                borderColor = if (done) PartyAccentEmerald else surfaceBg,
                                borderWidth = 1.6.dp
                            )
                            if (done) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .size(11.dp)
                                        .clip(CircleShape)
                                        .background(PartyAccentEmerald),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(8.dp)
                                    )
                                }
                            }
                        }
                    }
                    if (state.participants.size > 4) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(PartyAccentIndigo)
                                .border(1.5.dp, surfaceBg, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "+${state.participants.size - 4}",
                                color = Color.White,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                // Counter Capsule
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(surfaceBg)
                        .border(1.dp, borderColor, RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.party_swiping_counter, displayCardNum, totalCards),
                        color = onBgColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Sleek Gradient Progress Track
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressRatio.coerceAtLeast(0.03f))
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(2.dp))
                    .background(Brush.horizontalGradient(listOf(PartyAccentIndigo, PartyAccentEmerald)))
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        // 3-Card Layered Stack
        val currentCard = state.currentCard
        val nextCard = state.nextCard
        val thirdCard = state.thirdCard
        val pullLift = abs(dragProgress).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            if (thirdCard != null) {
                key("party_third_${room.roundNumber}_${thirdCard.mediaKey}") {
                    PartyPosterCardContent(
                        item = thirdCard,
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
                key("party_next_${room.roundNumber}_${nextCard.mediaKey}") {
                    PartyPosterCardContent(
                        item = nextCard,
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

            if (currentCard != null) {
                key("party_active_${room.roundNumber}_${currentCard.mediaKey}") {
                    PartySwipeablePosterCard(
                        item = currentCard,
                        isDark = isDark,
                        programmaticSwipe = pendingSwipeDir,
                        onDragProgressChanged = onDragProgressChanged,
                        onSwipeHandled = { dir ->
                            pendingSwipeDir = null
                            onDragProgressChanged(0f)
                            when (dir) {
                                PartySwipeDir.RIGHT -> onEvent(PartyEvent.OnSwipeRight)
                                PartySwipeDir.LEFT -> onEvent(PartyEvent.OnSwipeLeft)
                            }
                        },
                        onClick = { onCardClick(currentCard) }
                    )
                }
            }
        }

        // Floating Glass Control Dock
        val controlsEnabled = currentCard != null && pendingSwipeDir == null
        PartySwipeDock(
            controlsEnabled = controlsEnabled,
            dragProgress = if (controlsEnabled) dragProgress else 0f,
            participantsCount = state.participants.size,
            likedCount = state.localLikedKeys.size,
            isDark = isDark,
            surfaceBg = surfaceBg,
            borderColor = borderColor,
            secondaryText = secondaryText,
            onPassClick = { pendingSwipeDir = PartySwipeDir.LEFT },
            onLikeClick = { pendingSwipeDir = PartySwipeDir.RIGHT }
        )
    }
}

@Composable
private fun PartySwipeablePosterCard(
    item: PartyDeckItem,
    isDark: Boolean,
    programmaticSwipe: PartySwipeDir?,
    onDragProgressChanged: (Float) -> Unit,
    onSwipeHandled: (PartySwipeDir) -> Unit,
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

    fun animateOut(direction: PartySwipeDir) {
        if (isAnimatingOut) return
        isAnimatingOut = true
        coroutineScope.launch {
            val targetX = if (direction == PartySwipeDir.RIGHT) flyOutDistancePx else -flyOutDistancePx
            offsetX.animateTo(
                targetValue = targetX,
                animationSpec = tween(durationMillis = 210)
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

    PartyPosterCardContent(
        item = item,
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
                            isRightSwipe -> animateOut(PartySwipeDir.RIGHT)
                            isLeftSwipe -> animateOut(PartySwipeDir.LEFT)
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
internal fun PartyPosterCardContent(
    item: PartyDeckItem,
    isDark: Boolean,
    swipeProgress: Float,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val cardShape = RoundedCornerShape(24.dp)
    val cardBorderColor = when {
        swipeProgress > 0.15f -> PartyAccentEmerald.copy(alpha = 0.55f * swipeProgress)
        swipeProgress < -0.15f -> PartyAccentRose.copy(alpha = 0.55f * abs(swipeProgress))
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
                        spotColor = PartyAccentIndigo.copy(alpha = 0.22f)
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

        // Top scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(105.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = 0.52f), Color.Transparent)
                    )
                )
        )

        // Bottom scrim
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .height(290.dp)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            Color(0xFF0A0B10).copy(alpha = 0.65f),
                            Color(0xFF0A0B10).copy(alpha = 0.96f)
                        )
                    )
                )
        )

        // Top Genres + Year/Type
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
                                .background(resolvePartyGenreColor(genreId))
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

            val yearTypeText = if (item.releaseYear.isNotBlank()) "${item.releaseYear} • $typeLabel" else typeLabel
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

        // Swipe reaction stamp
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
                    .border(1.4.dp, PartyAccentEmerald, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = PartyAccentEmerald,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_like_stamp),
                    color = PartyAccentEmerald,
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
                    .border(1.4.dp, PartyAccentRose, RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = null,
                    tint = PartyAccentRose,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.discover_nope_stamp),
                    color = PartyAccentRose,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.3.sp
                )
            }
        }

        // Bottom Title, Rating, Overview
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
                Text(
                    text = item.title,
                    color = Color.White,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.4).sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 12.dp)
                )

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF12141E).copy(alpha = 0.84f))
                        .border(1.dp, PartyAccentGold.copy(alpha = 0.45f), RoundedCornerShape(50))
                        .padding(horizontal = 11.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = PartyAccentGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = item.formattedTmdbRating,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = item.overview.ifBlank { stringResource(Res.string.synopsis_empty) },
                color = Color.White.copy(alpha = 0.78f),
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PartySwipeDock(
    controlsEnabled: Boolean,
    dragProgress: Float,
    participantsCount: Int,
    likedCount: Int,
    isDark: Boolean,
    surfaceBg: Color,
    borderColor: Color,
    secondaryText: Color,
    onPassClick: () -> Unit,
    onLikeClick: () -> Unit
) {
    val leftPull = (-dragProgress).coerceIn(0f, 1f)
    val rightPull = dragProgress.coerceIn(0f, 1f)

    val leftScale by animateFloatAsState(
        targetValue = 1f + 0.14f * leftPull,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "partyDockLeftScale"
    )
    val rightScale by animateFloatAsState(
        targetValue = 1f + 0.14f * rightPull,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "partyDockRightScale"
    )
    val leftTint by animateColorAsState(
        targetValue = when {
            !controlsEnabled -> secondaryText.copy(alpha = 0.35f)
            leftPull > 0.1f -> Color.White
            else -> PartyAccentRose
        },
        animationSpec = tween(140),
        label = "partyDockLeftTint"
    )
    val rightTint by animateColorAsState(
        targetValue = when {
            !controlsEnabled -> secondaryText.copy(alpha = 0.35f)
            rightPull > 0.1f -> Color.White
            else -> PartyAccentEmerald
        },
        animationSpec = tween(140),
        label = "partyDockRightTint"
    )
    val leftFill by animateColorAsState(
        targetValue = if (leftPull > 0.12f) {
            PartyAccentRose.copy(alpha = 0.35f + 0.55f * leftPull)
        } else {
            PartyAccentRose.copy(alpha = if (isDark) 0.12f else 0.10f)
        },
        animationSpec = tween(140),
        label = "partyDockLeftFill"
    )
    val rightFill by animateColorAsState(
        targetValue = if (rightPull > 0.12f) {
            PartyAccentEmerald.copy(alpha = 0.35f + 0.55f * rightPull)
        } else {
            PartyAccentEmerald.copy(alpha = if (isDark) 0.12f else 0.10f)
        },
        animationSpec = tween(140),
        label = "partyDockRightFill"
    )

    val dockShape = RoundedCornerShape(30.dp)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 16.dp, bottom = 14.dp)
            .then(
                if (!isDark) {
                    Modifier.shadow(10.dp, dockShape, spotColor = Color.Black.copy(alpha = 0.10f))
                } else Modifier
            )
            .clip(dockShape)
            .background(surfaceBg)
            .border(
                width = 1.dp,
                brush = Brush.horizontalGradient(
                    listOf(
                        PartyAccentRose.copy(alpha = 0.25f + 0.5f * leftPull),
                        borderColor,
                        PartyAccentEmerald.copy(alpha = 0.25f + 0.5f * rightPull)
                    )
                ),
                shape = dockShape
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .scale(leftScale)
                .alpha(1f - 0.35f * rightPull)
                .clip(CircleShape)
                .background(leftFill)
                .border(1.2.dp, PartyAccentRose.copy(alpha = if (leftPull > 0.1f) 0.9f else 0.45f), CircleShape)
                .clickable(enabled = controlsEnabled, onClick = onPassClick),
            contentAlignment = Alignment.Center
        ) {
            PartyArrowIcon(pointLeft = true, color = leftTint, modifier = Modifier.width(24.dp).height(15.dp))
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "‹ ${stringResource(Res.string.discover_swipe_it)} ›",
                color = if (isDark) Color(0xFFC7CEDE) else Color(0xFF2D3342),
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = stringResource(Res.string.party_swiping_live_hint, participantsCount),
                color = secondaryText,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Box(
            modifier = Modifier
                .size(54.dp)
                .scale(rightScale)
                .alpha(1f - 0.35f * leftPull)
                .clip(CircleShape)
                .background(rightFill)
                .border(1.2.dp, PartyAccentEmerald.copy(alpha = if (rightPull > 0.1f) 0.9f else 0.45f), CircleShape)
                .clickable(enabled = controlsEnabled, onClick = onLikeClick),
            contentAlignment = Alignment.Center
        ) {
            PartyArrowIcon(pointLeft = false, color = rightTint, modifier = Modifier.width(24.dp).height(15.dp))
        }
    }
}

@Composable
private fun PartyArrowIcon(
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
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

@Composable
internal fun PartyWaitingOthersContent(
    state: PartyState,
    onEvent: (PartyEvent) -> Unit,
    onLeaveClick: () -> Unit
) {
    val room = state.room ?: return
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) Color(0xFF161822).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.97f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)

    val pulseTransition = rememberInfiniteTransition(label = "waitingRing")
    val ringScale by pulseTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100),
            repeatMode = RepeatMode.Reverse
        ),
        label = "waitingRingScale"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp)
    ) {
        PartyTopBar(
            title = room.displayCode,
            onBackClick = onLeaveClick
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Animated Waiting Hero Card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(24.dp))
                .background(cardBg)
                .border(1.dp, PartyAccentIndigo.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(72.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .scale(ringScale)
                        .clip(CircleShape)
                        .background(PartyAccentIndigo.copy(alpha = 0.16f))
                )
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(partyPrimaryGradient()),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            Text(
                text = stringResource(Res.string.party_waiting_title),
                color = onBgColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(Res.string.party_waiting_subtitle),
                color = secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PartyAccentEmerald.copy(alpha = if (isDark) 0.16f else 0.12f))
                    .border(1.dp, PartyAccentEmerald.copy(alpha = 0.40f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            ) {
                Text(
                    text = stringResource(
                        Res.string.party_waiting_progress_label,
                        state.evaluation.finishedCount,
                        state.evaluation.totalParticipants
                    ),
                    color = PartyAccentEmerald,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        // Live Participants Progress List
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(cardBg)
                .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            val total = room.deck.size.coerceAtLeast(1)
            state.participants.forEach { member ->
                val done = member.isFinishedForRound(room.roundNumber)
                val swiped = if (done) total else member.swipedForRound(room.roundNumber).coerceIn(0, total)
                val ratio = (swiped.toFloat() / total.toFloat()).coerceIn(0f, 1f)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PartyAvatarCircle(
                        uid = member.uid,
                        username = member.username,
                        avatarUrl = member.avatarUrl,
                        size = 40.dp,
                        borderColor = if (done) PartyAccentEmerald else borderColor,
                        borderWidth = if (done) 1.6.dp else 1.dp
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = member.username,
                                color = onBgColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            if (done) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = PartyAccentEmerald,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = stringResource(Res.string.party_member_done),
                                        color = PartyAccentEmerald,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            } else {
                                Text(
                                    text = stringResource(Res.string.party_member_swiping, swiped, total),
                                    color = secondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(ratio.coerceAtLeast(0.04f))
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (done) Brush.horizontalGradient(listOf(PartyAccentEmerald, PartyAccentIndigo))
                                        else partyPrimaryGradient()
                                    )
                            )
                        }
                    }
                }
            }
        }

        if (state.isHost) {
            Spacer(modifier = Modifier.height(20.dp))
            OutlinedButton(
                onClick = { onEvent(PartyEvent.OnFinishEarlyAsHost) },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(25.dp),
                border = BorderStroke(1.dp, PartyAccentIndigo.copy(alpha = 0.55f))
            ) {
                Text(
                    text = stringResource(Res.string.party_finish_early_button),
                    color = if (isDark) Color(0xFF9BB4E8) else PartyAccentIndigo,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
