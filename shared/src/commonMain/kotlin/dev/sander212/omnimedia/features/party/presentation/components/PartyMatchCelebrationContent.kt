@file:OptIn(ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.party.presentation.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TurnedInNot
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.features.discover.presentation.resolveGenreNameRes
import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.presentation.PartyEvent
import dev.sander212.omnimedia.features.party.presentation.PartyState
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun PartyMatchCelebrationContent(
    state: PartyState,
    onEvent: (PartyEvent) -> Unit,
    onCardClick: (PartyDeckItem) -> Unit,
    onLeaveClick: () -> Unit
) {
    val winner = state.evaluation.unanimousWinner
        ?: state.room?.let { r -> r.deck.firstOrNull { it.mediaKey == r.winnerMediaKey } }

    val isDark = isSystemInDarkTheme()
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val secondaryText = if (isDark) Color(0xFF9EA5BA) else Color(0xFF5F6575)
    val cardBg = if (isDark) Color(0xFF161822).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.97f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val fadeColor = if (isDark) Color(0xFF0D0E13) else Color(0xFFF5F6FA)

    if (winner == null) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Default.Warning,
                contentDescription = null,
                tint = PartyAccentGold,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(Res.string.error_loading),
                color = onBgColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            if (state.isHost) {
                OutlinedButton(
                    onClick = { onEvent(PartyEvent.OnBackToLobby) },
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, borderColor),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cardBg)
                ) {
                    Text(
                        text = stringResource(Res.string.party_back_to_lobby),
                        color = onBgColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }
            OutlinedButton(
                onClick = onLeaveClick,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, borderColor),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = cardBg)
            ) {
                Text(
                    text = stringResource(Res.string.party_leave_room),
                    color = onBgColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        return
    }

    // Entry choreography animations
    val burstProgress = remember(winner.mediaKey) { Animatable(0f) }
    val avatarConverge = remember(winner.mediaKey) { Animatable(0f) }
    val posterScale = remember(winner.mediaKey) { Animatable(0.62f) }
    val contentAlpha = remember(winner.mediaKey) { Animatable(0f) }

    LaunchedEffect(winner.mediaKey) {
        launch {
            burstProgress.animateTo(1f, tween(950, easing = FastOutSlowInEasing))
        }
        launch {
            avatarConverge.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        launch {
            posterScale.animateTo(
                1f,
                spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)
            )
        }
        launch {
            contentAlpha.animateTo(1f, tween(450))
        }
    }

    // Continuous alive ambient shimmer
    val infiniteTransition = rememberInfiniteTransition(label = "partyMatchPulse")
    val heartBeatScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "matchHeartScale"
    )
    val twinklePhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "matchSparklePhase"
    )

    val emeraldAccent = PartyAccentEmerald
    val goldAccent = PartyAccentGold
    val matchGradient = Brush.linearGradient(
        listOf(emeraldAccent, PartyAccentIndigo, goldAccent)
    )

    val isAddedToPlan = winner.mediaKey in state.addedToPlanKeys
    val isAddingToPlan = winner.mediaKey in state.addingToPlanKeys

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Celebratory Shockwave + Floating Sparkle Particles Canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width * 0.5f, size.height * 0.28f)
            val maxRadius = size.width * 0.62f

            // Expanding burst rings
            val ring1Radius = maxRadius * burstProgress.value
            val ring1Alpha = (1f - burstProgress.value).coerceIn(0f, 1f) * 0.55f
            if (ring1Alpha > 0.01f) {
                drawCircle(
                    color = emeraldAccent.copy(alpha = ring1Alpha),
                    radius = ring1Radius,
                    center = center,
                    style = Stroke(width = 3.dp.toPx())
                )
            }
            val ring2Progress = ((burstProgress.value - 0.16f) / 0.84f).coerceIn(0f, 1f)
            val ring2Alpha = (1f - ring2Progress) * 0.45f
            if (ring2Alpha > 0.01f) {
                drawCircle(
                    color = goldAccent.copy(alpha = ring2Alpha),
                    radius = maxRadius * 0.85f * ring2Progress,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Radiating celebration sparkles
            val particleColors = listOf(emeraldAccent, goldAccent, PartyAccentIndigo, Color(0xFF8AA8E6))
            for (i in 0 until 18) {
                val angle = (i * (2.0 * PI / 18.0)) + (twinklePhase * 0.08)
                val distFactor = 0.25f + (i % 4) * 0.18f
                val dist = maxRadius * distFactor * burstProgress.value
                val px = center.x + (cos(angle) * dist).toFloat()
                val py = center.y + (sin(angle) * dist * 0.78).toFloat()
                val twinkle = 0.45f + 0.55f * ((sin(twinklePhase + i * 0.9f) + 1f) / 2f)
                val radiusPx = (3.5f + (i % 3) * 2.2f) * twinkle * (0.4f + 0.6f * burstProgress.value)
                drawCircle(
                    color = particleColors[i % particleColors.size].copy(alpha = 0.70f * twinkle),
                    radius = radiusPx,
                    center = Offset(px, py)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 18.dp, bottom = 112.dp)
                .alpha(contentAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // PARTY MATCH Badge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PartyAccentEmerald.copy(alpha = if (isDark) 0.18f else 0.13f))
                    .border(1.dp, PartyAccentEmerald.copy(alpha = 0.55f), RoundedCornerShape(50))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = PartyAccentEmerald,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.party_match_badge),
                    color = PartyAccentEmerald,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.2.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = stringResource(Res.string.party_match_title),
                color = onBgColor,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.6).sp,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = if (state.participants.size == 2) {
                    stringResource(Res.string.party_match_subtitle_duo)
                } else {
                    stringResource(Res.string.party_match_subtitle_group, state.participants.size)
                },
                color = secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Converging Avatars Connect Visual
            MatchAvatarConnectionRow(
                participants = state.participants,
                convergeProgress = avatarConverge.value,
                heartBeatScale = heartBeatScale,
                isDark = isDark
            )

            Spacer(modifier = Modifier.height(22.dp))

            // Hero Poster with Glowing Gradient Border
            Box(
                modifier = Modifier
                    .scale(posterScale.value)
                    .width(210.dp)
                    .aspectRatio(2f / 3f)
                    .shadow(
                        elevation = 22.dp,
                        shape = RoundedCornerShape(24.dp),
                        spotColor = PartyAccentEmerald.copy(alpha = 0.45f)
                    )
                    .clip(RoundedCornerShape(24.dp))
                    .border(2.4.dp, matchGradient, RoundedCornerShape(24.dp))
                    .clickable { onCardClick(winner) }
            ) {
                AsyncImage(
                    model = winner.posterUrl,
                    contentDescription = winner.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                    error = rememberVectorPainter(Icons.Default.Warning)
                )

                // Top-Right Rating Pill on Poster
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Color(0xFF0E1016).copy(alpha = 0.84f))
                        .border(1.dp, PartyAccentGold.copy(alpha = 0.50f), RoundedCornerShape(50))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Star,
                        contentDescription = null,
                        tint = Color(0xFFFBBF24),
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = winner.formattedTmdbRating,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Winning Title Details Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(1.2.dp, matchGradient, RoundedCornerShape(22.dp))
                    .padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = winner.title,
                    color = onBgColor,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (winner.releaseYear.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = winner.releaseYear,
                        color = secondaryText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                val genreBadges = remember(winner.genreIds) {
                    winner.genreIds.mapNotNull { id ->
                        resolveGenreNameRes(id)?.let { id to it }
                    }.distinctBy { it.second }.take(3)
                }

                if (genreBadges.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        genreBadges.forEach { (genreId, res) ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDark) Color(0xFF1F2230) else Color(0xFFF3F4FA))
                                    .padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(resolvePartyGenreColor(genreId))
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

                if (winner.overview.isNotBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = winner.overview,
                        color = secondaryText,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Plan to Watch + Open Details
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { onEvent(PartyEvent.OnAddToPlanToWatch(winner)) },
                        enabled = !isAddedToPlan && !isAddingToPlan,
                        modifier = Modifier.weight(1f).height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        border = BorderStroke(
                            1.dp,
                            if (isAddedToPlan) PartyAccentEmerald else borderColor
                        )
                    ) {
                        if (isAddingToPlan) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = PartyAccentIndigo
                            )
                        } else {
                            Icon(
                                imageVector = if (isAddedToPlan) Icons.Default.Check else Icons.Default.TurnedInNot,
                                contentDescription = null,
                                tint = if (isAddedToPlan) PartyAccentEmerald else onBgColor.copy(alpha = 0.85f),
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (isAddedToPlan) Res.string.discover_added_to_plan else Res.string.discover_add_to_plan
                                ),
                                color = if (isAddedToPlan) PartyAccentEmerald else onBgColor.copy(alpha = 0.85f),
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
                            .height(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(partyPrimaryGradient())
                            .clickable { onCardClick(winner) }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(Res.string.discover_open_details),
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

        // Bottom Sticky Bar
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(fadeColor.copy(alpha = 0f), fadeColor.copy(alpha = 0.94f), fadeColor)
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isHost) {
                OutlinedButton(
                    onClick = { onEvent(PartyEvent.OnBackToLobby) },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, borderColor),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cardBg)
                ) {
                    Text(
                        text = stringResource(Res.string.party_back_to_lobby),
                        color = onBgColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(partyPrimaryGradient())
                        .clickable(enabled = !state.isStartingRound) { onEvent(PartyEvent.OnQuickRematch) }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isStartingRound) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(Res.string.party_quick_rematch),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            } else {
                OutlinedButton(
                    onClick = onLeaveClick,
                    modifier = Modifier.fillMaxWidth().height(50.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, borderColor),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cardBg)
                ) {
                    Text(
                        text = stringResource(Res.string.party_leave_room),
                        color = onBgColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
private fun MatchAvatarConnectionRow(
    participants: List<PartyParticipant>,
    convergeProgress: Float,
    heartBeatScale: Float,
    isDark: Boolean
) {
    if (participants.size == 2) {
        val left = participants[0]
        val right = participants[1]
        val slideOffset = ((1f - convergeProgress) * 44f).dp

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            PartyAvatarCircle(
                uid = left.uid,
                username = left.username,
                avatarUrl = left.avatarUrl,
                size = 56.dp,
                borderColor = PartyAccentEmerald,
                borderWidth = 2.2.dp,
                modifier = Modifier.offset(x = -slideOffset)
            )

            // Glowing Connect Beam + Pulsing Heart/Sparkle
            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(listOf(PartyAccentEmerald, PartyAccentGold))
                    )
            )

            Box(
                modifier = Modifier
                    .size(38.dp)
                    .scale(heartBeatScale)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(PartyAccentEmerald, PartyAccentIndigo)))
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }

            Box(
                modifier = Modifier
                    .width(20.dp)
                    .height(2.5.dp)
                    .background(
                        Brush.horizontalGradient(listOf(PartyAccentGold, PartyAccentIndigo))
                    )
            )

            PartyAvatarCircle(
                uid = right.uid,
                username = right.username,
                avatarUrl = right.avatarUrl,
                size = 56.dp,
                borderColor = PartyAccentIndigo,
                borderWidth = 2.2.dp,
                modifier = Modifier.offset(x = slideOffset)
            )
        }
    } else {
        // 3–8 participants overlapping glowing cluster
        val clusterBg = if (isDark) Color(0xFF161822) else Color.White
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .background(clusterBg.copy(alpha = 0.9f))
                .border(1.2.dp, PartyAccentEmerald.copy(alpha = 0.55f), RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy((-10).dp)) {
                participants.take(6).forEach { member ->
                    PartyAvatarCircle(
                        uid = member.uid,
                        username = member.username,
                        avatarUrl = member.avatarUrl,
                        size = 40.dp,
                        borderColor = PartyAccentEmerald,
                        borderWidth = 2.dp
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .scale(heartBeatScale)
                    .clip(CircleShape)
                    .background(PartyAccentEmerald),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Favorite,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }
    }
}
