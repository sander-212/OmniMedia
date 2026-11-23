@file:OptIn(ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.profile.presentation

import dev.sander212.omnimedia.core.ui.components.OmniOutlinedTextField

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.core.ui.components.OmniProfileSkeleton
import dev.sander212.omnimedia.features.friends.presentation.find.FindFriendsScreen
import dev.sander212.omnimedia.features.friends.presentation.share.ShareBottomSheet
import dev.sander212.omnimedia.features.friends.presentation.share.ShareTarget
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.presentation.WriteReviewScreen
import io.github.vinceglb.filekit.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.core.PickerMode
import io.github.vinceglb.filekit.core.PickerType
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

class ProfileScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<ProfileScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(Unit) {
            screenModel.refreshProfile()
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
        val primaryBlue = Color(0xFF5A75B3)
        var isShareSheetVisible by remember { mutableStateOf(false) }

        if (isShareSheetVisible) {
            val currentUid = Firebase.auth.currentUser?.uid ?: ""
            ShareBottomSheet(
                target = ShareTarget.Profile(
                    userId = currentUid,
                    username = state.username,
                    avatarUrl = state.avatarUrl,
                    bio = state.bio
                ),
                onDismiss = { isShareSheetVisible = false }
            )
        }

        if (state.reviewToDelete != null) {
            AlertDialog(
                onDismissRequest = { screenModel.onEvent(ProfileEvent.OnDismissDeleteReviewDialog) },
                containerColor = cardColor,
                title = {
                    Text(
                        text = stringResource(Res.string.review_delete_title),
                        color = onBgColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp
                    )
                },
                text = {
                    Text(
                        text = stringResource(Res.string.review_delete_confirm_message),
                        color = secondaryTextColor,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { screenModel.onEvent(ProfileEvent.OnConfirmDeleteReview) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE53935)),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.review_delete_confirm_button),
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { screenModel.onEvent(ProfileEvent.OnDismissDeleteReviewDialog) }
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
            OmniProfileSkeleton(isOwnProfile = true)
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bgColor)
                    .statusBarsPadding()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
            ) {
                Spacer(modifier = Modifier.height(16.dp))

                // Top Bar
                ProfileTopBar(
                    username = state.username,
                    onBgColor = onBgColor,
                    primaryBlue = primaryBlue,
                    onSettingsClick = { navigator.push(SettingsScreen()) },
                    onShareClick = { isShareSheetVisible = true }
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Stats Card
                ProfileStatsCard(
                    state = state,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryTextColor = secondaryTextColor
                )

                Spacer(modifier = Modifier.height(24.dp))

                // Bio
                SectionTitle(stringResource(Res.string.profile_bio), onBgColor)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(cardColor, RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    val displayBio = state.bio.ifBlank { stringResource(Res.string.profile_bio_empty) }
                    Text(
                        text = displayBio,
                        color = if (state.bio.isBlank()) secondaryTextColor.copy(alpha = 0.7f) else secondaryTextColor,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Favorite Genres
                SectionTitle(stringResource(Res.string.profile_favorite_genres), onBgColor)

                val selectedGenreOptions = remember(state.favoriteGenreIds, state.availableGenres) {
                    val map = state.availableGenres.associateBy { it.id }
                    state.favoriteGenreIds.mapNotNull { map[it] }
                }

                if (selectedGenreOptions.isEmpty()) {
                    ProfileEmptyStateCard(
                        icon = Icons.Outlined.FavoriteBorder,
                        title = stringResource(Res.string.profile_genres_empty),
                        subtitle = stringResource(Res.string.profile_genres_empty_hint),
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
                    SectionTitle(stringResource(Res.string.profile_friends), onBgColor)
                    if (state.friends.isNotEmpty()) {
                        Text(
                            text = stringResource(Res.string.profile_see_all),
                            color = primaryBlue,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .padding(bottom = 12.dp)
                                .clickable { navigator.push(FindFriendsScreen()) }
                        )
                    }
                }

                if (state.friends.isEmpty()) {
                    ProfileEmptyStateCard(
                        icon = Icons.Outlined.Person,
                        title = stringResource(Res.string.profile_friends_empty),
                        subtitle = stringResource(Res.string.profile_friends_empty_hint),
                        cardColor = cardColor,
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        primaryBlue = primaryBlue,
                        onClick = { navigator.push(FindFriendsScreen()) }
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(cardColor, RoundedCornerShape(16.dp))
                            .clickable { navigator.push(FindFriendsScreen()) }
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
                                        overflow = TextOverflow.Ellipsis,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            if (state.friends.size > 4) {
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(primaryBlue.copy(alpha = 0.16f), CircleShape)
                                        .clickable { navigator.push(FindFriendsScreen()) },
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

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = { navigator.push(FindFriendsScreen()) },
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Icon(imageVector = Icons.Outlined.Person, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(Res.string.profile_find_friends), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                Spacer(modifier = Modifier.height(24.dp))

                // My Reviews
                SectionTitle(stringResource(Res.string.profile_my_reviews), onBgColor)

                if (state.reviews.isEmpty()) {
                    ProfileEmptyStateCard(
                        icon = Icons.Default.Star,
                        title = stringResource(Res.string.profile_reviews_empty),
                        subtitle = stringResource(Res.string.profile_reviews_empty_hint),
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
                        ReviewCard(
                            review = review,
                            cardColor = cardColor,
                            onBgColor = onBgColor,
                            secondaryTextColor = secondaryTextColor,
                            primaryBlue = primaryBlue,
                            onEditClick = {
                                val preview = MediaPreview(
                                    id = review.mediaId,
                                    title = review.title,
                                    posterUrl = review.posterUrl,
                                    rating = review.rating.toString(),
                                    isMovie = review.mediaType == MediaType.MOVIE,
                                    mediaType = review.mediaType
                                )
                                navigator.push(
                                    WriteReviewScreen(
                                        mediaPreview = preview,
                                        releaseYear = review.releaseYear,
                                        initialRating = review.rating,
                                        initialText = review.text,
                                        initialSpoilers = review.containsSpoilers
                                    )
                                )
                            },
                            onDeleteClick = { screenModel.onEvent(ProfileEvent.OnRequestDeleteReview(review)) }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                    }

                    OutlinedButton(
                        onClick = {
                            val currentUid = Firebase.auth.currentUser?.uid ?: return@OutlinedButton
                            navigator.push(
                                UserReviewsListScreen(
                                    userId = currentUid,
                                    username = state.username,
                                    isOwnProfile = true
                                )
                            )
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                        border = BorderStroke(1.dp, primaryBlue),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = primaryBlue),
                        shape = RoundedCornerShape(24.dp)
                    ) {
                        Text(stringResource(Res.string.profile_view_all_reviews), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }
}

@Composable
private fun ProfileEmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    onClick: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor, RoundedCornerShape(16.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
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
private fun ProfileTopBar(
    username: String,
    onBgColor: Color,
    primaryBlue: Color,
    onSettingsClick: () -> Unit,
    onShareClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Outlined.Settings,
            contentDescription = stringResource(Res.string.settings_title),
            tint = primaryBlue,
            modifier = Modifier
                .size(26.dp)
                .clickable { onSettingsClick() }
        )
        Text(
            text = username,
            color = onBgColor,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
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
private fun ProfileStatsCard(state: ProfileState, cardColor: Color, onBgColor: Color, secondaryTextColor: Color) {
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
                model = state.avatarUrl,
                contentDescription = "Avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(135.dp)
                    .clip(CircleShape)
            )
            Spacer(modifier = Modifier.width(24.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    StatItem(
                        value = state.stats.movies.toString(),
                        label = stringResource(Res.string.profile_movies),
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatItem(
                        value = state.stats.series.toString(),
                        label = stringResource(Res.string.profile_series),
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(modifier = Modifier.fillMaxWidth()) {
                    StatItem(
                        value = state.stats.anime.toString(),
                        label = stringResource(Res.string.profile_anime),
                        onBgColor = onBgColor,
                        secondaryTextColor = secondaryTextColor,
                        modifier = Modifier.weight(1f)
                    )
                    StatItem(
                        value = state.stats.totalWatched.toString(),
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
private fun StatItem(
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
private fun SectionTitle(title: String, color: Color) {
    Text(
        text = title,
        color = color,
        fontSize = 18.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(bottom = 12.dp)
    )
}

@Composable
private fun ReviewCard(
    review: ReviewPreview,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(cardColor, RoundedCornerShape(16.dp))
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
                    Text(
                        text = review.yearType,
                        color = secondaryTextColor,
                        fontSize = 12.sp
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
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

                    Spacer(modifier = Modifier.width(8.dp))

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(primaryBlue.copy(alpha = 0.16f))
                            .clickable { onEditClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit Review",
                            tint = primaryBlue,
                            modifier = Modifier.size(17.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE53935).copy(alpha = 0.14f))
                            .clickable { onDeleteClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete Review",
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(17.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = review.text,
                color = secondaryTextColor,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = review.timeAgo, color = secondaryTextColor, fontSize = 12.sp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.FavoriteBorder,
                        contentDescription = "Likes",
                        tint = secondaryTextColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "${review.likes} ${stringResource(Res.string.profile_likes)}",
                        color = secondaryTextColor,
                        fontSize = 12.sp
                    )
                }
            }
        }
    }
}

@Composable
fun EditProfileDialog(state: ProfileState, onEvent: (ProfileEvent) -> Unit) {
    val coroutineScope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val primaryBlue = Color(0xFF5A75B3)
    val dialogBg = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val textColor = if (isDark) Color.White else Color.Black
    val fieldBgColor = if (isDark) Color(0xFF2A2A2A) else Color(0xFFF5F5F5)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF888888)

    val interactionSource = remember { MutableInteractionSource() }

    val imagePicker = rememberFilePickerLauncher(
        type = PickerType.Image,
        mode = PickerMode.Single,
        title = stringResource(Res.string.profile_edit_avatar_title)
    ) { file ->
        file?.let {
            coroutineScope.launch {
                val bytes = it.readBytes()
                onEvent(ProfileEvent.OnAvatarSelected(bytes))
            }
        }
    }

    Dialog(
        onDismissRequest = { onEvent(ProfileEvent.OnDismissEditDialog) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current

        val hideKeyboard: () -> Unit = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }
        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 720.dp)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    hideKeyboard()
                },
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = dialogBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Text(
                    text = stringResource(Res.string.profile_edit_title),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = textColor,
                    modifier = Modifier.padding(bottom = 20.dp)
                )
                Box(
                    modifier = Modifier
                        .size(120.dp)
                        .clip(CircleShape)
                        .clickable { imagePicker.launch() }
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = state.selectedAvatarBytes ?: state.avatarUrl,
                        contentDescription = stringResource(Res.string.profile_avatar_preview_cd),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = stringResource(Res.string.profile_change_photo_cd),
                            tint = Color.White,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
                Text(
                    text = stringResource(Res.string.profile_nickname_label),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                OmniOutlinedTextField(
                    value = state.editUsername,
                    onValueChange = { onEvent(ProfileEvent.OnUsernameChanged(it)) },
                    valueFilter = { it.take(20) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            hideKeyboard()
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldBgColor,
                        unfocusedContainerColor = fieldBgColor,
                        disabledContainerColor = fieldBgColor,
                        focusedBorderColor = primaryBlue,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor,
                        cursorColor = primaryBlue
                    )
                )
                Text(
                    text = "${state.editUsername.length} / 20",
                    color = secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, end = 4.dp),
                    textAlign = TextAlign.End
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(Res.string.profile_bio_label),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                OmniOutlinedTextField(
                    value = state.editBio,
                    onValueChange = { onEvent(ProfileEvent.OnBioChanged(it)) },
                    valueFilter = { it.take(300) },
                    placeholder = {
                        Text(
                            text = stringResource(Res.string.profile_bio_empty),
                            color = secondaryText.copy(alpha = 0.6f),
                            fontSize = 14.sp
                        )
                    },
                    singleLine = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldBgColor,
                        unfocusedContainerColor = fieldBgColor,
                        disabledContainerColor = fieldBgColor,
                        focusedBorderColor = primaryBlue,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor,
                        cursorColor = primaryBlue
                    )
                )
                Text(
                    text = "${state.editBio.length} / 300",
                    color = secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, end = 4.dp),
                    textAlign = TextAlign.End
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(Res.string.profile_edit_genres_label, state.editFavoriteGenreIds.size),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                )

                val isMaxReached = state.editFavoriteGenreIds.size >= 5

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    state.availableGenres.forEach { genreOption ->
                        val isSelected = state.editFavoriteGenreIds.contains(genreOption.id)
                        val isEnabled = isSelected || !isMaxReached

                        Box(
                            modifier = Modifier
                                .alpha(if (isEnabled) 1f else 0.45f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) primaryBlue else fieldBgColor)
                                .clickable(enabled = isEnabled) {
                                    hideKeyboard()
                                    onEvent(ProfileEvent.OnToggleFavoriteGenre(genreOption.id))
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(genreOption.nameRes),
                                color = if (isSelected) Color.White else textColor,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            hideKeyboard()
                            onEvent(ProfileEvent.OnDismissEditDialog)
                        },
                        enabled = !state.isSavingChanges,
                        colors = ButtonDefaults.textButtonColors(contentColor = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Text(stringResource(Res.string.profile_cancel_button), fontWeight = FontWeight.Medium, fontSize = 16.sp)
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            hideKeyboard()
                            onEvent(ProfileEvent.OnSaveChangesClicked)
                        },
                        enabled = !state.isSavingChanges && state.editUsername.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        if (state.isSavingChanges) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        } else {
                            Text(stringResource(Res.string.profile_save_button), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}
