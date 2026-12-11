@file:OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)

package dev.sander212.omnimedia.features.party.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler
import dev.sander212.omnimedia.core.utils.rememberShareTextLauncher
import dev.sander212.omnimedia.features.discover.presentation.resolveGenreNameRes
import dev.sander212.omnimedia.features.party.domain.model.PartyConstants
import dev.sander212.omnimedia.features.party.presentation.PartyEvent
import dev.sander212.omnimedia.features.party.presentation.PartyState
import kotlinx.coroutines.delay
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PartyLobbyContent(
    state: PartyState,
    onEvent: (PartyEvent) -> Unit,
    onBackClick: () -> Unit
) {
    val room = state.room ?: return
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) Color(0xFF161822).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.97f)
    val trackBg = if (isDark) Color(0xFF1C1F2C) else Color(0xFFEEF0F6)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val fadeColor = if (isDark) Color(0xFF0D0E13) else Color(0xFFF5F6FA)

    val clipboardManager = LocalClipboardManager.current
    val shareLauncher = rememberShareTextLauncher()
    var justCopied by remember { mutableStateOf(false) }

    LaunchedEffect(justCopied) {
        if (justCopied) {
            delay(2000L)
            justCopied = false
        }
    }

    val shareInviteUrl = remember(room.roomCode) { DeepLinkHandler.buildPartyShareUrl(room.roomCode) }
    val shareInviteMessage = stringResource(
        Res.string.party_share_invite_message,
        room.displayCode,
        shareInviteUrl
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 112.dp)
        ) {
            PartyTopBar(
                title = stringResource(Res.string.party_mode_title),
                onBackClick = onBackClick,
                trailingContent = {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(if (isDark) Color(0xFF1E212D) else Color.White)
                            .border(1.dp, borderColor, CircleShape)
                            .clickable { shareLauncher(shareInviteMessage) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(Res.string.party_invite_share_link),
                            tint = onBgColor,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Error Banner (e.g. deck empty)
            AnimatedVisibility(visible = state.errorCode != null) {
                state.errorCode?.let { errCode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(PartyAccentRose.copy(alpha = if (isDark) 0.16f else 0.11f))
                            .border(1.dp, PartyAccentRose.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = resolvePartyErrorMessage(errCode),
                            color = if (isDark) Color.White else onBgColor,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = PartyAccentRose,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onEvent(PartyEvent.OnDismissError) }
                        )
                    }
                }
            }

            // ROOM CODE Card (matches mockup top card)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (!isDark) {
                            Modifier.shadow(
                                elevation = 8.dp,
                                shape = RoundedCornerShape(22.dp),
                                spotColor = PartyAccentIndigo.copy(alpha = 0.14f)
                            )
                        } else Modifier
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(
                            listOf(
                                PartyAccentIndigo.copy(alpha = 0.42f),
                                borderColor
                            )
                        ),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(vertical = 20.dp, horizontal = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(Res.string.party_room_code_label),
                    color = secondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.6.sp
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = room.displayCode,
                        color = onBgColor,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.6.sp
                    )

                    Spacer(modifier = Modifier.width(12.dp))

                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (justCopied) PartyAccentEmerald.copy(alpha = 0.18f)
                                else trackBg
                            )
                            .border(
                                1.dp,
                                if (justCopied) PartyAccentEmerald.copy(alpha = 0.55f) else borderColor,
                                RoundedCornerShape(12.dp)
                            )
                            .clickable {
                                clipboardManager.setText(AnnotatedString(room.displayCode))
                                justCopied = true
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (justCopied) Icons.Default.Check else Icons.Default.ContentCopy,
                            contentDescription = stringResource(Res.string.party_invite_copy_code),
                            tint = if (justCopied) PartyAccentEmerald else onBgColor.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                AnimatedVisibility(visible = justCopied) {
                    Text(
                        text = stringResource(Res.string.party_code_copied),
                        color = PartyAccentEmerald,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Participants (N/8)
            Text(
                text = stringResource(
                    Res.string.party_participants_header,
                    state.participants.size,
                    PartyConstants.MAX_PARTICIPANTS
                ),
                color = onBgColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                state.participants.forEach { member ->
                    val isMemberHost = member.uid == room.hostId
                    val isMe = member.uid == state.currentUserId
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(66.dp)
                    ) {
                        PartyAvatarCircle(
                            uid = member.uid,
                            username = member.username,
                            avatarUrl = member.avatarUrl,
                            size = 58.dp,
                            borderColor = when {
                                isMemberHost -> PartyAccentIndigo
                                isMe -> PartyAccentEmerald.copy(alpha = 0.7f)
                                else -> borderColor
                            },
                            borderWidth = if (isMemberHost) 2.2.dp else 1.2.dp
                        )

                        Spacer(modifier = Modifier.height(7.dp))

                        if (isMemberHost) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(PartyAccentIndigo)
                                    .padding(horizontal = 9.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.party_host_badge),
                                    color = Color.White,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = member.username.substringBefore(" "),
                                color = if (isMe) PartyAccentEmerald else onBgColor.copy(alpha = 0.88f),
                                fontSize = 12.sp,
                                fontWeight = if (isMe) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                // Dashed "+ Invite" circle
                if (state.canInviteMore) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .width(66.dp)
                            .clickable { onEvent(PartyEvent.OnSetInviteSheetOpen(true)) }
                    ) {
                        Box(
                            modifier = Modifier.size(58.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                drawCircle(
                                    color = PartyAccentIndigo.copy(alpha = 0.65f),
                                    style = Stroke(
                                        width = 1.6.dp.toPx(),
                                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
                                    )
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(Res.string.party_invite_label),
                                tint = PartyAccentIndigo,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(7.dp))
                        Text(
                            text = stringResource(Res.string.party_invite_label),
                            color = PartyAccentIndigo,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(26.dp))

            // Session Preferences
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.party_session_preferences),
                    color = onBgColor,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            if (!state.isHost) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.party_host_only_hint),
                    color = secondaryText,
                    fontSize = 12.sp
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Preferences Card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(cardBg)
                    .border(1.dp, borderColor, RoundedCornerShape(20.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Media Type segmented selector
                Column {
                    Text(
                        text = stringResource(Res.string.party_media_type_label),
                        color = secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PartySegmentedControl(
                        options = listOf(
                            1 to stringResource(Res.string.cat_movies),
                            2 to stringResource(Res.string.cat_series),
                            3 to stringResource(Res.string.cat_anime),
                            0 to stringResource(Res.string.party_media_type_any)
                        ),
                        selectedOption = room.mediaTypeIndex,
                        enabled = state.isHost,
                        trackColor = trackBg,
                        borderColor = borderColor,
                        onBgColor = onBgColor,
                        onSelect = { onEvent(PartyEvent.OnMediaTypeSelected(it)) }
                    )
                }

                // Target Genres chips + "+ Add Genre"
                Column {
                    Text(
                        text = stringResource(Res.string.party_target_genres_label),
                        color = secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        if (room.genreIds.isEmpty()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(trackBg)
                                    .border(1.dp, borderColor, RoundedCornerShape(50))
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.party_any_genre_chip),
                                    color = secondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        } else {
                            room.genreIds.forEach { genreId ->
                                val genreRes = resolveGenreNameRes(genreId)
                                if (genreRes != null) {
                                    val genreColor = resolvePartyGenreColor(genreId)
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(genreColor.copy(alpha = if (isDark) 0.22f else 0.13f))
                                            .border(1.1.dp, genreColor.copy(alpha = 0.72f), RoundedCornerShape(50))
                                            .then(
                                                if (state.isHost) {
                                                    Modifier.clickable { onEvent(PartyEvent.OnRemoveGenre(genreId)) }
                                                } else Modifier
                                            )
                                            .padding(horizontal = 13.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = stringResource(genreRes),
                                            color = if (isDark) Color.White else onBgColor,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        if (state.isHost) {
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = null,
                                                tint = if (isDark) Color.White.copy(alpha = 0.75f) else secondaryText,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (state.isHost) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onEvent(PartyEvent.OnSetGenrePickerOpen(true)) }
                            ) {
                                Canvas(modifier = Modifier.matchParentSize()) {
                                    drawRoundRect(
                                        color = secondaryText.copy(alpha = 0.50f),
                                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                        style = Stroke(
                                            width = 1.2.dp.toPx(),
                                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f), 0f)
                                        )
                                    )
                                }
                                Text(
                                    text = stringResource(Res.string.party_add_genre_button),
                                    color = secondaryText,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }

                // Deck Size selector (15 / 20 / 25 titles)
                Column {
                    Text(
                        text = stringResource(Res.string.party_deck_size_label),
                        color = secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    PartySegmentedControl(
                        options = PartyConstants.DECK_SIZE_OPTIONS.map { count ->
                            count to stringResource(Res.string.party_deck_size_option, count)
                        },
                        selectedOption = room.deckSize,
                        enabled = state.isHost,
                        trackColor = trackBg,
                        borderColor = borderColor,
                        onBgColor = onBgColor,
                        onSelect = { onEvent(PartyEvent.OnDeckSizeSelected(it)) }
                    )
                }
            }
        }

        // Bottom Sticky Action Bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            fadeColor.copy(alpha = 0f),
                            fadeColor.copy(alpha = 0.94f),
                            fadeColor
                        )
                    )
                )
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (state.isHost) {
                if (state.participants.size < 2 && !state.isStartingRound) {
                    Text(
                        text = stringResource(Res.string.party_invite_more_hint),
                        color = secondaryText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .shadow(
                            elevation = if (isDark) 0.dp else 10.dp,
                            shape = RoundedCornerShape(27.dp),
                            spotColor = PartyAccentDeepBlue.copy(alpha = 0.40f)
                        )
                        .clip(RoundedCornerShape(27.dp))
                        .background(partyPrimaryGradient())
                        .clickable(enabled = !state.isStartingRound) {
                            onEvent(PartyEvent.OnStartSwiping)
                        }
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (state.isStartingRound) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(Res.string.party_preparing_deck),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = stringResource(Res.string.discover_start_button),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                val pulseTransition = rememberInfiniteTransition(label = "waitingHostPulse")
                val pulseAlpha by pulseTransition.animateFloat(
                    initialValue = 0.45f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(900),
                        repeatMode = RepeatMode.Reverse
                    ),
                    label = "waitingHostDotAlpha"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .clip(RoundedCornerShape(27.dp))
                        .background(cardBg)
                        .border(1.dp, PartyAccentIndigo.copy(alpha = 0.45f), RoundedCornerShape(27.dp))
                        .padding(horizontal = 20.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .alpha(pulseAlpha)
                            .clip(CircleShape)
                            .background(PartyAccentIndigo)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(Res.string.party_waiting_host_start),
                        color = onBgColor,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    // Genre Picker Bottom Sheet
    if (state.isGenrePickerOpen && state.isHost) {
        PartyGenrePickerSheet(
            state = state,
            onEvent = onEvent,
            onDismiss = { onEvent(PartyEvent.OnSetGenrePickerOpen(false)) }
        )
    }

    // Invite Friends Bottom Sheet
    if (state.isInviteSheetOpen) {
        PartyInviteBottomSheet(
            roomCode = room.roomCode,
            participantUids = state.participantUids,
            invitedUserIds = state.invitedUserIds,
            onInviteUser = { uid -> onEvent(PartyEvent.OnInviteFriend(uid)) },
            onDismiss = { onEvent(PartyEvent.OnSetInviteSheetOpen(false)) }
        )
    }
}

@Composable
private fun <T> PartySegmentedControl(
    options: List<Pair<T, String>>,
    selectedOption: T,
    enabled: Boolean,
    trackColor: Color,
    borderColor: Color,
    onBgColor: Color,
    onSelect: (T) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.78f)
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
                label = "partySegmentAlpha"
            )
            val textColor by animateColorAsState(
                targetValue = if (isSelected) Color.White else onBgColor.copy(alpha = 0.72f),
                animationSpec = tween(180),
                label = "partySegmentText"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                PartyAccentIndigo.copy(alpha = pillAlpha),
                                PartyAccentDeepBlue.copy(alpha = pillAlpha)
                            )
                        )
                    )
                    .clickable(enabled = enabled) { onSelect(value) }
                    .padding(vertical = 10.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    color = textColor,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun PartyGenrePickerSheet(
    state: PartyState,
    onEvent: (PartyEvent) -> Unit,
    onDismiss: () -> Unit
) {
    val room = state.room ?: return
    val isDark = isSystemInDarkTheme()
    val sheetBg = if (isDark) Color(0xFF14151C) else Color(0xFFFAFAFA)
    val chipBg = if (isDark) Color(0xFF1C1E2A) else Color.White
    val borderColor = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val selectedSet = room.genreIds.toSet()
    val maxReached = selectedSet.size >= PartyConstants.MAX_GENRES

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(Res.string.party_genres_sheet_title),
                    color = onBgColor,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                if (state.profileFavoriteGenres.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(PartyAccentIndigo.copy(alpha = if (isDark) 0.18f else 0.10f))
                            .border(1.dp, PartyAccentIndigo.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .clickable { onEvent(PartyEvent.OnApplyProfileGenres) }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Favorite,
                            contentDescription = null,
                            tint = PartyAccentIndigo,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = stringResource(Res.string.discover_use_profile_genres),
                            color = if (isDark) Color(0xFF8AA8E6) else PartyAccentIndigo,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = stringResource(Res.string.discover_genres_hint),
                color = secondaryText,
                fontSize = 12.sp
            )

            Spacer(modifier = Modifier.height(14.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                state.availableGenres.forEach { genre ->
                    val isSelected = genre.id in selectedSet
                    val isDisabled = maxReached && !isSelected
                    val bg by animateColorAsState(
                        targetValue = if (isSelected) genre.color.copy(alpha = if (isDark) 0.25f else 0.16f) else chipBg,
                        animationSpec = tween(160),
                        label = "partyGenreChipBg"
                    )
                    val bdr by animateColorAsState(
                        targetValue = if (isSelected) genre.color else borderColor,
                        animationSpec = tween(160),
                        label = "partyGenreChipBdr"
                    )

                    Row(
                        modifier = Modifier
                            .alpha(if (isDisabled) 0.40f else 1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(bg)
                            .border(if (isSelected) 1.2.dp else 1.dp, bdr, RoundedCornerShape(12.dp))
                            .clickable(enabled = !isDisabled || isSelected) {
                                onEvent(PartyEvent.OnToggleGenre(genre.id))
                            }
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isSelected) {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(genre.color),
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
                                    .background(genre.color)
                            )
                        }
                        Spacer(modifier = Modifier.width(7.dp))
                        Text(
                            text = stringResource(genre.nameRes),
                            color = if (isSelected && isDark) Color.White else onBgColor.copy(alpha = 0.9f),
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(partyPrimaryGradient())
                    .clickable(onClick = onDismiss),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.party_genres_sheet_done),
                    color = Color.White,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
