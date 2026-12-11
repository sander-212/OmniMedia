package dev.sander212.omnimedia.features.friends.presentation.mail

import dev.sander212.omnimedia.core.ui.components.OmniBackButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.components.OmniUserListSkeleton
import dev.sander212.omnimedia.features.discover.presentation.resolveGenreNameRes
import dev.sander212.omnimedia.features.friends.domain.model.FriendRequestStatus
import dev.sander212.omnimedia.features.friends.domain.model.MailNotification
import dev.sander212.omnimedia.features.friends.domain.model.MailNotificationType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomCodeFormatter
import dev.sander212.omnimedia.features.party.presentation.PartyModeScreen
import dev.sander212.omnimedia.features.profile.presentation.navigateToUserProfile
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.time.Clock

class MailScreen : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<MailScreenModel>()
        val state by screenModel.state.collectAsState()

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF101012) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1A1A1F) else Color(0xFFFFFFFF)
        val cardBorderColor = if (isDark) Color(0xFF282830) else Color(0xFFEEEEEE)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFF8E8E96) else Color(0xFF666666)
        val primaryBlue = Color(0xFF5A75B3)

        val filteredNotifications = remember(state.notifications, state.selectedTab) {
            when (state.selectedTab) {
                MailFilterTab.ALL -> state.notifications
                MailFilterTab.ACTIVITY -> state.notifications.filter {
                    it.type == MailNotificationType.REVIEW_LIKE ||
                            it.type == MailNotificationType.FRIEND_ACCEPTED ||
                            it.type == MailNotificationType.MEDIA_RECOMMENDATION ||
                            it.type == MailNotificationType.PROFILE_SHARE
                }
                MailFilterTab.INVITES -> state.notifications.filter {
                    it.type == MailNotificationType.FRIEND_REQUEST ||
                            it.type == MailNotificationType.PARTY_INVITE
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .statusBarsPadding()
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OmniBackButton(onClick = { navigator.pop() })

                Text(
                    text = stringResource(Res.string.mail_title),
                    color = onBgColor,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.size(40.dp))
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Filter Chips Row (All, Activity, Invites)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MailFilterChip(
                    title = stringResource(Res.string.mail_tab_all),
                    isSelected = state.selectedTab == MailFilterTab.ALL,
                    primaryBlue = primaryBlue,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { screenModel.onEvent(MailEvent.OnTabSelected(MailFilterTab.ALL)) }
                )
                MailFilterChip(
                    title = stringResource(Res.string.mail_tab_activity),
                    isSelected = state.selectedTab == MailFilterTab.ACTIVITY,
                    primaryBlue = primaryBlue,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { screenModel.onEvent(MailEvent.OnTabSelected(MailFilterTab.ACTIVITY)) }
                )
                MailFilterChip(
                    title = stringResource(Res.string.mail_tab_invites),
                    isSelected = state.selectedTab == MailFilterTab.INVITES,
                    primaryBlue = primaryBlue,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = { screenModel.onEvent(MailEvent.OnTabSelected(MailFilterTab.INVITES)) }
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            if (state.isLoading) {
                OmniUserListSkeleton(modifier = Modifier.weight(1f))
            } else if (filteredNotifications.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(cardColor)
                        .border(1.dp, cardBorderColor, RoundedCornerShape(20.dp))
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(primaryBlue.copy(alpha = 0.14f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Email,
                                contentDescription = null,
                                tint = primaryBlue,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(Res.string.mail_empty),
                            color = secondaryTextColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    items(filteredNotifications, key = { it.id }) { notification ->
                        MailNotificationCard(
                            notification = notification,
                            cardColor = cardColor,
                            cardBorderColor = cardBorderColor,
                            onBgColor = onBgColor,
                            secondaryTextColor = secondaryTextColor,
                            primaryBlue = primaryBlue,
                            onSenderClick = {
                                when (notification.type) {
                                    MailNotificationType.MEDIA_RECOMMENDATION -> {
                                        val mediaId = notification.targetMediaId
                                        if (mediaId != null) {
                                            val resolvedType = notification.targetMediaType ?: MediaType.MOVIE
                                            navigator.push(
                                                MediaDetailScreen(
                                                    MediaPreview(
                                                        id = mediaId,
                                                        title = notification.targetMediaTitle ?: "",
                                                        posterUrl = notification.targetMediaPosterUrl ?: "",
                                                        rating = notification.targetMediaRating ?: "0.0",
                                                        isMovie = notification.targetMediaIsMovie ?: (resolvedType == MediaType.MOVIE),
                                                        mediaType = resolvedType
                                                    )
                                                )
                                            )
                                        }
                                    }
                                    MailNotificationType.PROFILE_SHARE -> {
                                        val sharedUid = notification.sharedProfileUserId
                                        if (!sharedUid.isNullOrBlank()) {
                                            navigator.navigateToUserProfile(
                                                userId = sharedUid,
                                                initialUsername = notification.sharedProfileUsername ?: "",
                                                initialAvatarUrl = notification.sharedProfileAvatarUrl
                                            )
                                        } else if (notification.senderId.isNotBlank()) {
                                            navigator.navigateToUserProfile(
                                                userId = notification.senderId,
                                                initialUsername = notification.senderUsername,
                                                initialAvatarUrl = notification.senderAvatarUrl
                                            )
                                        }
                                    }
                                    MailNotificationType.PARTY_INVITE -> {
                                        val code = notification.partyRoomCode
                                        if (!code.isNullOrBlank()) {
                                            navigator.push(
                                                PartyModeScreen(
                                                    initialRoomCode = code,
                                                    inviteNotificationId = notification.id
                                                )
                                            )
                                        }
                                    }
                                    else -> {
                                        if (notification.senderId.isNotBlank()) {
                                            navigator.navigateToUserProfile(
                                                userId = notification.senderId,
                                                initialUsername = notification.senderUsername,
                                                initialAvatarUrl = notification.senderAvatarUrl
                                            )
                                        }
                                    }
                                }
                            },
                            onAcceptClick = {
                                if (notification.type == MailNotificationType.PARTY_INVITE) {
                                    val code = notification.partyRoomCode
                                    if (!code.isNullOrBlank()) {
                                        navigator.push(
                                            PartyModeScreen(
                                                initialRoomCode = code,
                                                inviteNotificationId = notification.id
                                            )
                                        )
                                    }
                                } else {
                                    screenModel.onEvent(MailEvent.OnAcceptFriendRequest(notification))
                                }
                            },
                            onIgnoreClick = {
                                if (notification.type == MailNotificationType.PARTY_INVITE) {
                                    screenModel.onEvent(MailEvent.OnDeclinePartyInvite(notification))
                                } else {
                                    screenModel.onEvent(MailEvent.OnIgnoreFriendRequest(notification))
                                }
                            },
                            onDeleteClick = {
                                screenModel.onEvent(MailEvent.OnDeleteNotification(notification))
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MailFilterChip(
    title: String,
    isSelected: Boolean,
    primaryBlue: Color,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(if (isSelected) primaryBlue else cardColor)
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = title,
            color = if (isSelected) Color.White else onBgColor.copy(alpha = 0.85f),
            fontSize = 14.sp,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
        )
    }
}

@Composable
private fun MailNotificationCard(
    notification: MailNotification,
    cardColor: Color,
    cardBorderColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    onSenderClick: () -> Unit,
    onAcceptClick: () -> Unit,
    onIgnoreClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val isPendingFriendInvite = notification.type == MailNotificationType.FRIEND_REQUEST &&
            notification.status == FriendRequestStatus.PENDING
    val isPendingPartyInvite = notification.type == MailNotificationType.PARTY_INVITE &&
            !notification.partyRoomCode.isNullOrBlank()
    val isPendingInvite = isPendingFriendInvite || isPendingPartyInvite

    val actionText = when (notification.type) {
        MailNotificationType.FRIEND_REQUEST -> stringResource(Res.string.mail_friend_request_text)
        MailNotificationType.FRIEND_ACCEPTED -> stringResource(Res.string.mail_friend_accepted_text)
        MailNotificationType.REVIEW_LIKE -> stringResource(Res.string.mail_liked_review_text)
        MailNotificationType.MEDIA_RECOMMENDATION -> stringResource(Res.string.mail_recommended_media_text)
        MailNotificationType.PROFILE_SHARE -> stringResource(Res.string.mail_shared_profile_text)
        MailNotificationType.PARTY_INVITE -> stringResource(Res.string.mail_party_invite_text)
    }

    val (iconVector, iconTint, iconBgColor) = when (notification.type) {
        MailNotificationType.FRIEND_REQUEST,
        MailNotificationType.FRIEND_ACCEPTED -> Triple(
            Icons.Outlined.Person,
            Color(0xFF2ECC71),
            Color(0xFF1DB954).copy(alpha = 0.15f)
        )
        MailNotificationType.REVIEW_LIKE -> Triple(
            Icons.Outlined.FavoriteBorder,
            Color(0xFFE53935),
            Color(0xFFE53935).copy(alpha = 0.15f)
        )
        MailNotificationType.MEDIA_RECOMMENDATION,
        MailNotificationType.PROFILE_SHARE -> Triple(
            Icons.Outlined.Share,
            primaryBlue,
            primaryBlue.copy(alpha = 0.16f)
        )
        MailNotificationType.PARTY_INVITE -> Triple(
            Icons.Outlined.Group,
            primaryBlue,
            primaryBlue.copy(alpha = 0.16f)
        )
    }

    val timeAgoText = formatRelativeTime(notification.createdAt)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .border(1.dp, cardBorderColor, RoundedCornerShape(20.dp))
            .clickable { onSenderClick() }
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(iconBgColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = iconVector,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = onBgColor)) {
                                append(notification.senderUsername)
                            }
                            withStyle(SpanStyle(fontWeight = FontWeight.Normal, color = onBgColor.copy(alpha = 0.88f))) {
                                append(actionText)
                            }
                        },
                        fontSize = 15.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.weight(1f)
                    )

                    Spacer(modifier = Modifier.width(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = timeAgoText,
                            color = secondaryTextColor,
                            fontSize = 12.sp,
                            maxLines = 1,
                            softWrap = false
                        )

                        if (!isPendingInvite) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(0xFFE53935).copy(alpha = 0.14f))
                                    .clickable { onDeleteClick() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Delete,
                                    contentDescription = "Delete Notification",
                                    tint = Color(0xFFE53935),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                if (notification.type == MailNotificationType.REVIEW_LIKE && !notification.reviewSnippet.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val titleSuffix = notification.targetMediaTitle?.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""
                    Text(
                        text = "\"${notification.reviewSnippet}\"$titleSuffix",
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        fontStyle = FontStyle.Italic,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (notification.type == MailNotificationType.MEDIA_RECOMMENDATION && !notification.targetMediaTitle.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = notification.targetMediaTitle,
                        color = primaryBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (notification.type == MailNotificationType.PROFILE_SHARE && !notification.sharedProfileUsername.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    val sharedHandle = "@${notification.sharedProfileUsername.trim().lowercase().replace(" ", "_")}"
                    Text(
                        text = "${notification.sharedProfileUsername} ($sharedHandle)",
                        color = primaryBlue,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (isPendingPartyInvite) {
                    val displayCode = PartyRoomCodeFormatter.formatDisplay(notification.partyRoomCode.orEmpty())
                    val genreLabels = notification.partyGenreIds
                        .mapNotNull { resolveGenreNameRes(it) }
                        .distinct()
                        .take(2)
                        .map { stringResource(it) }
                    val mediaTypeLabel = when (notification.partyMediaTypeIndex) {
                        1 -> stringResource(Res.string.cat_movies)
                        2 -> stringResource(Res.string.cat_series)
                        3 -> stringResource(Res.string.cat_anime)
                        else -> stringResource(Res.string.party_media_type_any)
                    }
                    val detailLabel = if (genreLabels.isNotEmpty()) {
                        genreLabels.joinToString(" & ")
                    } else {
                        mediaTypeLabel
                    }
                    val roomPrefix = stringResource(Res.string.mail_party_room_prefix, displayCode)

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "$roomPrefix • $detailLabel",
                        color = secondaryTextColor,
                        fontSize = 13.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onAcceptClick,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.mail_party_join_room),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onIgnoreClick,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, cardBorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryTextColor),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.mail_party_decline),
                                color = secondaryTextColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                if (isPendingFriendInvite) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onAcceptClick,
                            shape = RoundedCornerShape(20.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.mail_accept),
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        OutlinedButton(
                            onClick = onIgnoreClick,
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, cardBorderColor),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = secondaryTextColor),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 0.dp),
                            modifier = Modifier.height(38.dp)
                        ) {
                            Text(
                                text = stringResource(Res.string.mail_ignore),
                                color = secondaryTextColor,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun formatRelativeTime(createdAtMillis: Long): String {
    if (createdAtMillis <= 0L) return stringResource(Res.string.mail_time_just_now)
    val now = Clock.System.now().toEpochMilliseconds()
    val diffSec = ((now - createdAtMillis) / 1000L).coerceAtLeast(0L)
    val diffMin = diffSec / 60L
    val diffHours = diffMin / 60L
    val diffDays = diffHours / 24L

    return when {
        diffMin < 1L -> stringResource(Res.string.mail_time_just_now)
        diffMin < 60L -> stringResource(Res.string.mail_time_minutes_ago, diffMin.toInt())
        diffHours < 24L -> stringResource(Res.string.mail_time_hours_ago, diffHours.toInt())
        else -> stringResource(Res.string.mail_time_days_ago, diffDays.toInt())
    }
}
