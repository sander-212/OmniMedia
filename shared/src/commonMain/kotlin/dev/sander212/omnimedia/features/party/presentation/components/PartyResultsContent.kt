@file:OptIn(ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.party.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.features.discover.presentation.resolveGenreNameRes
import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyRankedItem
import dev.sander212.omnimedia.features.party.presentation.PartyEvent
import dev.sander212.omnimedia.features.party.presentation.PartyState
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

@Composable
internal fun PartyResultsContent(
    state: PartyState,
    onEvent: (PartyEvent) -> Unit,
    onCardClick: (PartyDeckItem) -> Unit,
    onLeaveClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val fadeColor = if (isDark) Color(0xFF0D0E13) else Color(0xFFF5F6FA)
    val cardBg = if (isDark) Color(0xFF151720).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.97f)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val winnerGradient = Brush.linearGradient(listOf(PartyAccentEmerald, PartyAccentIndigo, PartyAccentGold))

    val eval = state.evaluation
    val rankedItems = eval.rankedResults
    val topLeader = rankedItems.firstOrNull()
    val scrollState = rememberScrollState()
    val cardTopPositions = remember { mutableStateMapOf<String, Float>() }
    val density = LocalDensity.current
    val scrollRevealMarginPx = with(density) { 20.dp.toPx() }

    LaunchedEffect(state.highlightedTieWinnerKey, state.tiePickScrollNonce) {
        val targetKey = state.highlightedTieWinnerKey ?: return@LaunchedEffect
        withFrameNanos { }
        val targetY = cardTopPositions[targetKey] ?: return@LaunchedEffect
        val desiredScroll = (targetY - scrollRevealMarginPx)
            .roundToInt()
            .coerceIn(0, scrollState.maxValue)
        scrollState.animateScrollTo(
            value = desiredScroll,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 18.dp)
                .padding(top = 12.dp, bottom = 104.dp)
        ) {
            PartyTopBar(
                title = state.room?.displayCode ?: stringResource(Res.string.party_mode_title),
                onBackClick = onLeaveClick
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Results Badge
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PartyAccentIndigo.copy(alpha = if (isDark) 0.18f else 0.11f))
                    .border(1.dp, PartyAccentIndigo.copy(alpha = 0.45f), RoundedCornerShape(50))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.Groups,
                    contentDescription = null,
                    tint = PartyAccentIndigo,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = stringResource(Res.string.party_results_badge, eval.totalParticipants.coerceAtLeast(1)),
                    color = if (isDark) Color(0xFFA7BEEE) else PartyAccentIndigo,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (rankedItems.isEmpty()) {
                // Empty state: 0 likes across the whole deck
                Spacer(modifier = Modifier.height(24.dp))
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
                            .size(58.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(partyPrimaryGradient()),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = stringResource(Res.string.party_results_empty_title),
                        color = onBgColor,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = stringResource(Res.string.party_results_empty_subtitle),
                        color = secondaryText,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                val titleText = if (eval.hasClearMajorityWinner && topLeader != null) {
                    stringResource(Res.string.party_results_majority_title)
                } else {
                    stringResource(Res.string.party_results_ranked_title)
                }
                val subtitleText = if (eval.hasClearMajorityWinner && topLeader != null) {
                    stringResource(
                        Res.string.party_results_majority_subtitle,
                        topLeader.voteCount,
                        topLeader.totalParticipants
                    )
                } else {
                    stringResource(Res.string.party_results_ranked_subtitle)
                }

                Text(
                    text = titleText,
                    color = onBgColor,
                    fontSize = 25.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.5).sp
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = subtitleText,
                    color = secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Tie-Breaker Random Picker CTA when top vote count is tied across 2+ titles
                if (eval.topTiedItems.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(
                                elevation = if (isDark) 0.dp else 8.dp,
                                shape = RoundedCornerShape(16.dp),
                                spotColor = PartyAccentDeepBlue.copy(alpha = 0.35f)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .background(partyPrimaryGradient())
                            .clickable { onEvent(PartyEvent.OnPickRandomTieWinner) }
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
                            text = stringResource(Res.string.party_results_surprise_tie),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(18.dp))
                }

                // Ranked Leaderboard Cards (sorted by vote count DESC)
                rankedItems.forEach { ranked ->
                    val isHighlighted = ranked.isMajorityPick ||
                        state.highlightedTieWinnerKey == ranked.item.mediaKey
                    PartyRankedResultCard(
                        ranked = ranked,
                        isHighlighted = isHighlighted,
                        isAddedToPlan = ranked.item.mediaKey in state.addedToPlanKeys,
                        isAddingToPlan = ranked.item.mediaKey in state.addingToPlanKeys,
                        isDark = isDark,
                        cardBg = cardBg,
                        borderColor = borderColor,
                        onBgColor = onBgColor,
                        secondaryText = secondaryText,
                        winnerGradient = winnerGradient,
                        onPositionedY = { y -> cardTopPositions[ranked.item.mediaKey] = y },
                        onCardClick = { onCardClick(ranked.item) },
                        onAddToPlanClick = { onEvent(PartyEvent.OnAddToPlanToWatch(ranked.item)) }
                    )
                }
            }
        }

        // Sticky Footer Actions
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
                .padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.isHost) {
                OutlinedButton(
                    onClick = { onEvent(PartyEvent.OnBackToLobby) },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, borderColor),
                    colors = ButtonDefaults.outlinedButtonColors(containerColor = cardBg)
                ) {
                    Text(
                        text = stringResource(Res.string.party_back_to_lobby),
                        color = onBgColor,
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
                    modifier = Modifier.fillMaxWidth().height(48.dp),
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
private fun PartyRankedResultCard(
    ranked: PartyRankedItem,
    isHighlighted: Boolean,
    isAddedToPlan: Boolean,
    isAddingToPlan: Boolean,
    isDark: Boolean,
    cardBg: Color,
    borderColor: Color,
    onBgColor: Color,
    secondaryText: Color,
    winnerGradient: Brush,
    onPositionedY: (Float) -> Unit,
    onCardClick: () -> Unit,
    onAddToPlanClick: () -> Unit
) {
    val item = ranked.item
    val scale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.015f else 1f,
        label = "rankedCardScale"
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                onPositionedY(coords.positionInParent().y)
            }
            .padding(bottom = 14.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .then(
                if (!isDark) {
                    Modifier.shadow(
                        elevation = if (isHighlighted) 12.dp else 4.dp,
                        shape = RoundedCornerShape(20.dp),
                        spotColor = if (isHighlighted) PartyAccentEmerald.copy(alpha = 0.30f) else Color.Black.copy(alpha = 0.08f)
                    )
                } else Modifier
            )
            .clip(RoundedCornerShape(20.dp))
            .background(cardBg)
            .then(
                if (isHighlighted) {
                    Modifier.border(1.8.dp, winnerGradient, RoundedCornerShape(20.dp))
                } else {
                    Modifier.border(1.dp, borderColor, RoundedCornerShape(20.dp))
                }
            )
            .clickable(onClick = onCardClick)
            .padding(14.dp)
    ) {
        // Highlighted Majority / Tie Winner Badge
        if (isHighlighted) {
            Row(
                modifier = Modifier
                    .padding(bottom = 10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(winnerGradient)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.EmojiEvents,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = stringResource(
                        Res.string.party_results_top_pick_badge,
                        ranked.voteCount,
                        ranked.totalParticipants
                    ),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .width(88.dp)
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
                // Rank #1, #2, #3 badge
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(
                            if (ranked.rank == 1) PartyAccentGold.copy(alpha = 0.92f)
                            else Color(0xFF0E1016).copy(alpha = 0.78f)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "#${ranked.rank}",
                        color = if (ranked.rank == 1) Color(0xFF14161F) else Color.White,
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

                Spacer(modifier = Modifier.height(6.dp))

                // Vote Count Pill + Rating Pill
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(PartyAccentEmerald.copy(alpha = if (isDark) 0.18f else 0.12f))
                            .border(0.8.dp, PartyAccentEmerald.copy(alpha = 0.42f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = stringResource(
                                Res.string.party_results_votes_badge,
                                ranked.voteCount,
                                ranked.totalParticipants
                            ),
                            color = PartyAccentEmerald,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(PartyAccentGold.copy(alpha = if (isDark) 0.16f else 0.12f))
                            .border(0.8.dp, PartyAccentGold.copy(alpha = 0.35f), RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = PartyAccentGold,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = item.formattedTmdbRating,
                            color = onBgColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Vote share progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.07f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(ranked.voteRatio.coerceAtLeast(0.08f))
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(PartyAccentEmerald, PartyAccentIndigo)))
                    )
                }

                Spacer(modifier = Modifier.height(9.dp))

                // Overlapping Voter Avatars + Year/Genres
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy((-6).dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ranked.likedBy.take(6).forEach { voter ->
                            PartyAvatarCircle(
                                uid = voter.uid,
                                username = voter.username,
                                avatarUrl = voter.avatarUrl,
                                size = 24.dp,
                                borderColor = cardBg,
                                borderWidth = 1.5.dp
                            )
                        }
                    }

                    if (item.releaseYear.isNotBlank()) {
                        Text(
                            text = item.releaseYear,
                            color = secondaryText,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                val genreBadges = item.genreIds.mapNotNull { id ->
                    resolveGenreNameRes(id)?.let { id to it }
                }.distinctBy { it.second }.take(2)
                if (genreBadges.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(7.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        genreBadges.forEach { (genreId, res) ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDark) Color(0xFF1F2230) else Color(0xFFF3F4FA))
                                    .padding(horizontal = 7.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(resolvePartyGenreColor(genreId))
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = stringResource(res),
                                    color = secondaryText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onAddToPlanClick,
                enabled = !isAddedToPlan && !isAddingToPlan,
                modifier = Modifier.weight(1f).height(40.dp),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                border = BorderStroke(1.dp, if (isAddedToPlan) PartyAccentEmerald else borderColor)
            ) {
                if (isAddingToPlan) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(15.dp),
                        strokeWidth = 2.dp,
                        color = PartyAccentIndigo
                    )
                } else {
                    Icon(
                        imageVector = if (isAddedToPlan) Icons.Default.Check else Icons.Default.TurnedInNot,
                        contentDescription = null,
                        tint = if (isAddedToPlan) PartyAccentEmerald else onBgColor.copy(alpha = 0.85f),
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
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
                    .height(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(partyPrimaryGradient())
                    .clickable(onClick = onCardClick)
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
