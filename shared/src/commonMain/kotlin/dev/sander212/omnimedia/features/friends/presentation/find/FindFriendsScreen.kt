package dev.sander212.omnimedia.features.friends.presentation.find

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.profile.presentation.navigateToUserProfile
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

data class FindFriendsScreen(
    val viewingUserId: String? = null,
    val viewingUsername: String = ""
) : Screen {

    override val key: ScreenKey
        get() = "find_friends_${viewingUserId ?: "self"}"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<FindFriendsScreenModel>()
        val state by screenModel.state.collectAsState()

        val focusManager = LocalFocusManager.current
        val keyboardController = LocalSoftwareKeyboardController.current

        LaunchedEffect(viewingUserId, viewingUsername) {
            screenModel.onEvent(FindFriendsEvent.OnInit(viewingUserId, viewingUsername))
        }

        val isOwnList = viewingUserId.isNullOrBlank()
        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF101012) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1C1C20) else Color(0xFFFFFFFF)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFF8E8E96) else Color(0xFF666666)
        val primaryBlue = Color(0xFF5A75B3)
        val removeRed = Color(0xFFE53935)

        val friendToRemove = state.friendToRemove
        if (friendToRemove != null) {
            AlertDialog(
                onDismissRequest = { screenModel.onEvent(FindFriendsEvent.OnDismissRemoveFriendDialog) },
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
                            friendToRemove.username
                        ),
                        color = secondaryTextColor,
                        fontSize = 14.sp,
                        lineHeight = 20.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { screenModel.onEvent(FindFriendsEvent.OnConfirmRemoveFriend) },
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
                        onClick = { screenModel.onEvent(FindFriendsEvent.OnDismissRemoveFriendDialog) }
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

        val rootInteraction = remember { MutableInteractionSource() }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .statusBarsPadding()
                .clickable(
                    interactionSource = rootInteraction,
                    indication = null
                ) {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                }
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cardColor)
                        .clickable { navigator.pop() },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = onBgColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = if (isOwnList) {
                        stringResource(Res.string.find_friends_title)
                    } else {
                        stringResource(Res.string.profile_friends)
                    },
                    color = onBgColor,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.size(40.dp))
            }

            Spacer(modifier = Modifier.height(22.dp))

            if (isOwnList) {
                // Search Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(cardColor)
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = null,
                            tint = secondaryTextColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.searchQuery.isEmpty()) {
                                Text(
                                    text = stringResource(Res.string.find_friends_search_hint),
                                    color = secondaryTextColor,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = state.searchQuery,
                                onValueChange = { screenModel.onEvent(FindFriendsEvent.OnSearchQueryChanged(it)) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    color = onBgColor,
                                    fontSize = 14.sp
                                ),
                                cursorBrush = SolidColor(primaryBlue),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                keyboardActions = KeyboardActions(
                                    onSearch = {
                                        focusManager.clearFocus()
                                        keyboardController?.hide()
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (state.searchQuery.isNotEmpty()) {
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear",
                                tint = secondaryTextColor,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable {
                                        screenModel.onEvent(FindFriendsEvent.OnSearchQueryChanged(""))
                                    }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }

            val isSearchActive = isOwnList && state.searchQuery.trim().isNotEmpty()

            if (state.isLoading || state.isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = primaryBlue)
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 32.dp)
                ) {
                    if (isSearchActive) {
                        item {
                            Text(
                                text = stringResource(Res.string.find_friends_search_results),
                                color = onBgColor,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                        }

                        if (state.searchResults.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(cardColor)
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(Res.string.find_friends_no_results),
                                        color = secondaryTextColor,
                                        fontSize = 14.sp
                                    )
                                }
                            }
                        } else {
                            items(state.searchResults, key = { "search_${it.uid}" }) { user ->
                                FriendUserRowCard(
                                    user = user,
                                    cardColor = cardColor,
                                    onBgColor = onBgColor,
                                    secondaryTextColor = secondaryTextColor,
                                    primaryBlue = primaryBlue,
                                    removeRed = removeRed,
                                    showActions = true,
                                    onUserClick = {
                                        navigator.navigateToUserProfile(
                                            userId = user.uid,
                                            initialUsername = user.username,
                                            initialAvatarUrl = user.avatarUrl
                                        )
                                    },
                                    onAddClick = {
                                        screenModel.onEvent(FindFriendsEvent.OnSendFriendRequest(user))
                                    },
                                    onAcceptClick = {
                                        screenModel.onEvent(FindFriendsEvent.OnAcceptFriendRequest(user))
                                    },
                                    onRemoveClick = {
                                        screenModel.onEvent(FindFriendsEvent.OnRequestRemoveFriend(user))
                                    }
                                )
                            }
                        }

                        item {
                            Spacer(modifier = Modifier.height(12.dp))
                        }
                    }

                    item {
                        val headerText = if (isOwnList) {
                            stringResource(Res.string.find_friends_your_friends, state.friends.size)
                        } else if (state.viewingUsername.isNotBlank()) {
                            stringResource(Res.string.find_friends_user_friends, state.viewingUsername, state.friends.size)
                        } else {
                            stringResource(Res.string.find_friends_your_friends, state.friends.size)
                        }
                        Text(
                            text = headerText,
                            color = onBgColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }

                    if (state.friends.isEmpty()) {
                        item {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(cardColor)
                                    .padding(horizontal = 16.dp, vertical = 20.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .background(primaryBlue.copy(alpha = 0.14f), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Person,
                                        contentDescription = null,
                                        tint = primaryBlue,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(
                                            if (isOwnList) Res.string.profile_friends_empty else Res.string.user_profile_friends_empty
                                        ),
                                        color = onBgColor,
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(
                                            if (isOwnList) Res.string.profile_friends_empty_hint else Res.string.user_profile_friends_empty_hint
                                        ),
                                        color = secondaryTextColor,
                                        fontSize = 13.sp,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                        }
                    } else {
                        items(state.friends, key = { "friend_${it.uid}" }) { friend ->
                            FriendUserRowCard(
                                user = friend,
                                cardColor = cardColor,
                                onBgColor = onBgColor,
                                secondaryTextColor = secondaryTextColor,
                                primaryBlue = primaryBlue,
                                removeRed = removeRed,
                                showActions = isOwnList,
                                onUserClick = {
                                    navigator.navigateToUserProfile(
                                        userId = friend.uid,
                                        initialUsername = friend.username,
                                        initialAvatarUrl = friend.avatarUrl
                                    )
                                },
                                onAddClick = {},
                                onAcceptClick = {},
                                onRemoveClick = {
                                    screenModel.onEvent(FindFriendsEvent.OnRequestRemoveFriend(friend))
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
private fun FriendUserRowCard(
    user: FriendUser,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    removeRed: Color,
    showActions: Boolean,
    onUserClick: () -> Unit,
    onAddClick: () -> Unit,
    onAcceptClick: () -> Unit,
    onRemoveClick: () -> Unit
) {
    val watchedText = when {
        user.seriesWatched > user.moviesWatched && user.seriesWatched >= user.animeWatched ->
            stringResource(Res.string.find_friends_series_watched, user.seriesWatched)
        user.animeWatched > user.moviesWatched && user.animeWatched > user.seriesWatched ->
            stringResource(Res.string.find_friends_anime_watched, user.animeWatched)
        else ->
            stringResource(Res.string.find_friends_movies_watched, user.moviesWatched)
    }

    val handleTag = "@${user.username.trim().lowercase().replace(" ", "_")}"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(cardColor)
            .clickable { onUserClick() }
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = user.avatarUrl,
            contentDescription = user.username,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(50.dp)
                .clip(CircleShape)
        )

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = user.username,
                color = onBgColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = "$handleTag • $watchedText",
                color = secondaryTextColor,
                fontSize = 12.sp,
                lineHeight = 16.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (showActions) {
            Spacer(modifier = Modifier.width(12.dp))

            when (user.relationshipStatus) {
                FriendshipStatus.FRIEND -> {
                    Text(
                        text = stringResource(Res.string.find_friends_remove),
                        color = removeRed,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onRemoveClick() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
                FriendshipStatus.REQUEST_SENT -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(secondaryTextColor.copy(alpha = 0.14f))
                            .padding(horizontal = 14.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.find_friends_sent),
                            color = secondaryTextColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                FriendshipStatus.REQUEST_RECEIVED -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(primaryBlue)
                            .clickable { onAcceptClick() }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.find_friends_accept),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                FriendshipStatus.NONE -> {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .background(primaryBlue)
                            .clickable { onAddClick() }
                            .padding(horizontal = 16.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.find_friends_add),
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
