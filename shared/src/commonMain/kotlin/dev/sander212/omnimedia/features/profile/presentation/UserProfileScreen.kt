@file:OptIn(ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.profile.presentation

import dev.sander212.omnimedia.core.ui.components.OmniBackButton

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.Navigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler
import dev.sander212.omnimedia.core.ui.components.OmniProfileSkeleton
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.friends.presentation.find.FindFriendsScreen
import dev.sander212.omnimedia.features.friends.presentation.share.ShareBottomSheet
import dev.sander212.omnimedia.features.friends.presentation.share.ShareTarget
import dev.sander212.omnimedia.features.home.presentation.HomeScreen
import dev.sander212.omnimedia.features.library.presentation.UserLibraryScreen
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

fun Navigator.navigateToUserProfile(
    userId: String,
    initialUsername: String = "",
    initialAvatarUrl: String? = null
) {
    if (userId.isBlank()) return
    val currentUid = Firebase.auth.currentUser?.uid

    if (currentUid != null && userId == currentUid) {
        DeepLinkHandler.requestHomeTab(4)
        if (items.any { it is HomeScreen }) {
            popUntil { it is HomeScreen }
        }
        return
    }

    val currentScreen = lastItem
    if (currentScreen is UserProfileScreen && currentScreen.userId == userId) {
        return
    }

    if (items.any { it is UserProfileScreen && it.userId == userId }) {
        popUntil { it is UserProfileScreen && it.userId == userId }
        return
    }

    push(
        UserProfileScreen(
            userId = userId,
            initialUsername = initialUsername,
            initialAvatarUrl = initialAvatarUrl
        )
    )
}

data class UserProfileScreen(
    val userId: String,
    val initialUsername: String = "",
    val initialAvatarUrl: String? = null
) : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<UserProfileScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(userId) {
            screenModel.onEvent(
                UserProfileEvent.OnInit(
                    userId = userId,
                    initialUsername = initialUsername,
                    initialAvatarUrl = initialAvatarUrl
                )
            )
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
        val primaryBlue = Color(0xFF5A75B3)
        val removeRed = Color(0xFFE53935)
        var isShareSheetVisible by remember { mutableStateOf(false) }

        if (isShareSheetVisible) {
            ShareBottomSheet(
                target = ShareTarget.Profile(
                    userId = state.userId,
                    username = state.username,
                    avatarUrl = state.avatarUrl,
                    bio = state.bio
                ),
                onDismiss = { isShareSheetVisible = false }
            )
        }

        if (state.showRemoveFriendDialog) {
            AlertDialog(
                onDismissRequest = { screenModel.onEvent(UserProfileEvent.OnDismissRemoveFriendDialog) },
                containerColor = cardColor,
                shape = RoundedCornerShape(20.dp),
                title = {
                    Text(
                        text = stringResource(Res.string.find_friends_remove_confirm_title),
                        color = onBgColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                },
                text = {
                    Text(
                        text = stringResource(
                            Res.string.find_friends_remove_confirm_message,
                            state.username
                        ),
                        color = secondaryTextColor,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { screenModel.onEvent(UserProfileEvent.OnConfirmRemoveFriend) },
                        colors = ButtonDefaults.buttonColors(containerColor = removeRed),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.find_friends_remove),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { screenModel.onEvent(UserProfileEvent.OnDismissRemoveFriendDialog) }
                    ) {
                        Text(
                            text = stringResource(Res.string.profile_cancel_button),
                            color = secondaryTextColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
        }

        if (state.isLoading) {
            OmniProfileSkeleton(
                isOwnProfile = false,
                onBackClick = { navigator.pop() }
            )
        } else if (state.isNotFound) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))
                OmniBackButton(onClick = { navigator.pop() })
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .clip(CircleShape)
                                .background(primaryBlue.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Person,
                                contentDescription = null,
                                tint = primaryBlue,
                                modifier = Modifier.size(38.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(18.dp))
                        Text(
                            text = stringResource(Res.string.user_profile_not_found_title),
                            color = onBgColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = stringResource(Res.string.user_profile_not_found_message),
                            color = secondaryTextColor,
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Top Bar
                UserProfileTopBar(
                    username = state.username,
                    onBgColor = onBgColor,
                    primaryBlue = primaryBlue,
                    onBackClick = { navigator.pop() },
                    onShareClick = { isShareSheetVisible = true }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Stats Card
                UserProfileStatsCard(
                    avatarUrl = state.avatarUrl,
                    stats = state.stats,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor
                )

                val currentUid = Firebase.auth.currentUser?.uid
                if (currentUid != null && currentUid != state.userId) {
                    Spacer(modifier = Modifier.height(16.dp))

                    when (state.friendshipStatus) {
                        FriendshipStatus.NONE -> {
                            Button(
                                onClick = { screenModel.onEvent(UserProfileEvent.OnSendFriendRequest) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(Res.string.user_profile_add_friend),
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        FriendshipStatus.REQUEST_SENT -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .clip(RoundedCornerShape(24.dp))
                                    .background(cardColor)
                                    .border(1.dp, secondaryTextColor.copy(alpha = 0.28f), RoundedCornerShape(24.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = secondaryTextColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(Res.string.user_profile_request_sent),
                                        color = secondaryTextColor,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        FriendshipStatus.REQUEST_RECEIVED -> {
                            Button(
                                onClick = { screenModel.onEvent(UserProfileEvent.OnAcceptFriendRequest) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(Res.string.user_profile_accept_request),
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        FriendshipStatus.FRIEND -> {
                            OutlinedButton(
                                onClick = { screenModel.onEvent(UserProfileEvent.OnRequestRemoveFriend) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp),
                                border = BorderStroke(1.dp, removeRed.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = removeRed),
                                shape = RoundedCornerShape(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Person,
                                    contentDescription = null,
                                    tint = removeRed,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(Res.string.user_profile_in_friends),
                                    color = removeRed,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Bio
                UserProfileSectionTitle(stringResource(Res.string.profile_bio), onBgColor)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardColor, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    val displayBio = state.bio.ifBlank { stringResource(Res.string.user_profile_bio_empty) }
                    Text(
                        text = displayBio,
                        color = if (state.bio.isBlank()) secondaryTextColor.copy(alpha = 0.7f) else secondaryTextColor,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Favorite Genres
                UserProfileSectionTitle(stringResource(Res.string.profile_favorite_genres), onBgColor)

                val selectedGenreOptions = remember(state.favoriteGenreIds, state.availableGenres) {
                    val map = state.availableGenres.associateBy { it.id }
                    state.favoriteGenreIds.mapNotNull { map[it] }
                }

                if (selectedGenreOptions.isEmpty()) {
                    UserProfileEmptyStateCard(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = stringResource(Res.string.user_profile_genres_empty),
                        subtitle = stringResource(Res.string.user_profile_genres_empty_hint),
                        cardColor = cardColor,
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        primaryBlue = primaryBlue
                    )
                } else {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        selectedGenreOptions.forEach { genreOption ->
                            Box(
                                modifier = Modifier
                                    .background(cardColor, CircleShape)
                                    .border(1.dp, primaryBlue.copy(alpha = 0.35f), CircleShape)
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = stringResource(genreOption.nameRes),
                                    color = onBgColor,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Friends
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserProfileSectionTitle(stringResource(Res.string.profile_friends), onBgColor)
                    if (state.friends.isNotEmpty()) {
                        Text(
                            text = stringResource(Res.string.profile_see_all),
                            color = primaryBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .clickable {
                                    navigator.push(
                                        FindFriendsScreen(
                                            viewingUserId = state.userId,
                                            viewingUsername = state.username
                                        )
                                    )
                                }
                        )
                    }
                }

                if (state.friends.isEmpty()) {
                    UserProfileEmptyStateCard(
                        icon = Icons.Outlined.Person,
                        title = stringResource(Res.string.user_profile_friends_empty),
                        subtitle = stringResource(Res.string.user_profile_friends_empty_hint),
                        cardColor = cardColor,
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        primaryBlue = primaryBlue
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardColor, RoundedCornerShape(16.dp))
                            .clickable {
                                navigator.push(
                                    FindFriendsScreen(
                                        viewingUserId = state.userId,
                                        viewingUsername = state.username
                                    )
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            state.friends.take(4).forEach { friend ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier
                                        .widthIn(max = 68.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable {
                                            navigator.navigateToUserProfile(
                                                userId = friend.uid,
                                                initialUsername = friend.username,
                                                initialAvatarUrl = friend.avatarUrl
                                            )
                                        }
                                        .padding(vertical = 2.dp)
                                ) {
                                    AsyncImage(
                                        model = friend.avatarUrl,
                                        contentDescription = friend.username,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(CircleShape)
                                            .border(1.5.dp, primaryBlue.copy(alpha = 0.45f), CircleShape)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = friend.username,
                                        color = onBgColor,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (state.friends.size > 4) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(primaryBlue.copy(alpha = 0.16f), CircleShape)
                                        .clickable {
                                            navigator.push(
                                                FindFriendsScreen(
                                                    viewingUserId = state.userId,
                                                    viewingUsername = state.username
                                                )
                                            )
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "+${state.friends.size - 4}",
                                        color = primaryBlue,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Library (Movies Lists, Series Lists, Anime Lists)
                UserProfileSectionTitle(stringResource(Res.string.user_profile_library), onBgColor)

                UserLibraryCategoryRowCard(
                    title = stringResource(Res.string.user_profile_movies_lists),
                    accentColor = Color(0xFF5A75B3),
                    isDark = isDark,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        navigator.push(
                            UserLibraryScreen(
                                userId = state.userId,
                                username = state.username,
                                initialCategoryIndex = 0
                            )
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                UserLibraryCategoryRowCard(
                    title = stringResource(Res.string.user_profile_series_lists),
                    accentColor = Color(0xFF4E8C85),
                    isDark = isDark,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        navigator.push(
                            UserLibraryScreen(
                                userId = state.userId,
                                username = state.username,
                                initialCategoryIndex = 1
                            )
                        )
                    }
                )

                Spacer(modifier = Modifier.height(12.dp))

                UserLibraryCategoryRowCard(
                    title = stringResource(Res.string.user_profile_anime_lists),
                    accentColor = Color(0xFF8E6B9E),
                    isDark = isDark,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor,
                    onClick = {
                        navigator.push(
                            UserLibraryScreen(
                                userId = state.userId,
                                username = state.username,
                                initialCategoryIndex = 2
                            )
                        )
                    }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // User's Reviews
                UserProfileSectionTitle(stringResource(Res.string.user_profile_reviews), onBgColor)

                if (state.reviews.isEmpty()) {
                    UserProfileEmptyStateCard(
                        icon = Icons.Default.Star,
                        title = stringResource(Res.string.user_profile_reviews_empty),
                        subtitle = stringResource(Res.string.user_profile_reviews_empty_hint),
                        cardColor = cardColor,
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        primaryBlue = primaryBlue
                    )
                } else {
                    Text(
                        text = stringResource(Res.string.profile_recent_reviews),
                        color = secondaryTextColor,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    state.reviews.take(3).forEach { review ->
                        UserProfileReviewCard(
                            review = review,
                            cardColor = cardColor,
                            onBgColor = onBgColor,
                            secondaryTextColor = secondaryTextColor,
                            primaryBlue = primaryBlue,
                            onMediaClick = {
                                val preview = MediaPreview(
                                    id = review.mediaId,
                                    title = review.title,
                                    posterUrl = review.posterUrl,
                                    rating = review.rating.toString(),
                                    isMovie = review.isMovie,
                                    mediaType = review.mediaType
                                )
                                navigator.push(MediaDetailScreen(preview))
                            },
                            onLikeClick = {
                                screenModel.onEvent(UserProfileEvent.OnToggleReviewLike(review))
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedButton(
                        onClick = {
                            navigator.push(
                                UserReviewsListScreen(
                                    userId = state.userId,
                                    username = state.username,
                                    isOwnProfile = false
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        border = BorderStroke(1.dp, primaryBlue),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryBlue),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.profile_view_all_reviews),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun UserProfileTopBar(
    username: String,
    onBgColor: Color,
    primaryBlue: Color,
    onBackClick: () -> Unit,
    onShareClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OmniBackButton(onClick = onBackClick)
        Text(
            text = username,
            color = onBgColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Icon(
            imageVector = Icons.Outlined.Share,
            contentDescription = "Share",
            tint = primaryBlue,
            modifier = Modifier
                .size(24.dp)
                .clickable { onShareClick() }
        )
    }
}

@Composable
private fun UserProfileStatsCard(
    avatarUrl: String,
    stats: UserStats,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 200.dp)
            .background(cardColor, RoundedCornerShape(24.dp))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = "Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(135.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    UserStatItem(
                        value = stats.movies.toString(),
                        label = stringResource(Res.string.profile_movies),
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        modifier = Modifier.weight(1f)
                    )
                    UserStatItem(
                        value = stats.series.toString(),
                        label = stringResource(Res.string.profile_series),
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    UserStatItem(
                        value = stats.anime.toString(),
                        label = stringResource(Res.string.profile_anime),
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        modifier = Modifier.weight(1f)
                    )
                    UserStatItem(
                        value = stats.totalWatched.toString(),
                        label = stringResource(Res.string.profile_total_watched),
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun UserStatItem(
    value: String,
    label: String,
    onBgColor: Color,
    secondaryTextColor: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Text(
            text = value,
            color = onBgColor,
            fontSize = 23.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = label,
            color = secondaryTextColor,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UserProfileSectionTitle(title: String, color: Color) {
    Text(
        text = title,
        color = color,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 12.dp)
    )
}

@Composable
private fun UserLibraryCategoryRowCard(
    title: String,
    accentColor: Color,
    isDark: Boolean,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    onClick: () -> Unit
) {
    val backLayerColor = accentColor.copy(alpha = if (isDark) 0.22f else 0.20f)
    val middleLayerColor = accentColor.copy(alpha = if (isDark) 0.44f else 0.40f)
    val frontLayerColor = accentColor.copy(alpha = if (isDark) 0.78f else 0.75f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor, RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .width(50.dp)
                    .height(44.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .padding(start = 16.dp)
                        .width(28.dp)
                        .height(36.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(backLayerColor)
                        .border(1.dp, cardColor, RoundedCornerShape(7.dp))
                )
                Box(
                    modifier = Modifier
                        .padding(start = 8.dp)
                        .width(30.dp)
                        .height(39.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(middleLayerColor)
                        .border(1.2.dp, cardColor, RoundedCornerShape(7.dp))
                )
                Box(
                    modifier = Modifier
                        .width(32.dp)
                        .height(42.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(frontLayerColor)
                        .border(1.2.dp, cardColor, RoundedCornerShape(7.dp))
                )
            }

            Spacer(modifier = Modifier.width(18.dp))

            Text(
                text = title,
                color = onBgColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = secondaryTextColor,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun UserProfileEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor, RoundedCornerShape(16.dp))
            .padding(horizontal = 16.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .background(primaryBlue.copy(alpha = 0.14f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = primaryBlue,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = onBgColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                color = secondaryTextColor,
                fontSize = 13.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun UserProfileReviewCard(
    review: UserProfileReviewItem,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    onMediaClick: () -> Unit,
    onLikeClick: () -> Unit
) {
    var spoilerRevealed by remember(review.mediaId, review.mediaType) {
        mutableStateOf(!review.containsSpoilers)
    }
    val likeActiveColor = Color(0xFFE53935)
    val canLike = !review.isOwnReview

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor, RoundedCornerShape(16.dp))
            .clickable { onMediaClick() }
            .padding(16.dp)
    ) {
        Column {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = review.title,
                        color = onBgColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val localizedType = when (review.mediaType) {
                        MediaType.MOVIE -> stringResource(Res.string.media_type_movie)
                        MediaType.SERIAL -> stringResource(Res.string.media_type_series)
                        MediaType.ANIME -> stringResource(Res.string.media_type_anime)
                    }
                    val localizedYearType = if (review.releaseYear.isNotBlank() && review.releaseYear != "N/A") {
                        "${review.releaseYear} • $localizedType"
                    } else {
                        localizedType
                    }
                    Text(
                        text = localizedYearType,
                        color = secondaryTextColor,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier
                        .background(primaryBlue, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = review.rating.toString(),
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!spoilerRevealed) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(primaryBlue.copy(alpha = 0.14f))
                        .clickable { spoilerRevealed = true }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Warning,
                        contentDescription = null,
                        tint = Color(0xFFF59E0B),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(Res.string.review_spoiler_warning),
                        color = onBgColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            } else {
                Text(
                    text = review.text,
                    color = secondaryTextColor,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pillBgColor = if (review.isLikedByCurrentUser) {
                    likeActiveColor.copy(alpha = 0.14f)
                } else {
                    secondaryTextColor.copy(alpha = 0.1f)
                }
                val iconTint = if (review.isLikedByCurrentUser) likeActiveColor else secondaryTextColor

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(pillBgColor)
                        .then(if (canLike) Modifier.clickable { onLikeClick() } else Modifier)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (review.isLikedByCurrentUser) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = "Likes",
                        tint = iconTint,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = "${review.likes} ${stringResource(Res.string.profile_likes)}",
                        color = if (review.isLikedByCurrentUser) likeActiveColor else secondaryTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
