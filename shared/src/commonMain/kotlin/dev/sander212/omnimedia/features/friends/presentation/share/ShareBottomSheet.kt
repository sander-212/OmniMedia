package dev.sander212.omnimedia.features.friends.presentation.share

import dev.sander212.omnimedia.core.ui.components.OmniBasicTextField

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler
import dev.sander212.omnimedia.core.utils.rememberShareTextLauncher
import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveFriendsUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SearchUsersUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ShareMediaWithUserUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ShareProfileWithUserUseCase
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

private val shareDeliveryScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

sealed interface ShareTarget {
    data class Media(
        val media: MediaPreview,
        val releaseYear: String = ""
    ) : ShareTarget

    data class Profile(
        val userId: String,
        val username: String,
        val avatarUrl: String,
        val bio: String = ""
    ) : ShareTarget
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareBottomSheet(
    target: ShareTarget,
    onDismiss: () -> Unit
) {
    val observeFriendsUseCase = koinInject<ObserveFriendsUseCase>()
    val searchUsersUseCase = koinInject<SearchUsersUseCase>()
    val shareMediaWithUserUseCase = koinInject<ShareMediaWithUserUseCase>()
    val shareProfileWithUserUseCase = koinInject<ShareProfileWithUserUseCase>()

    val scope = rememberCoroutineScope()
    val clipboardManager = LocalClipboardManager.current
    val shareTextLauncher = rememberShareTextLauncher()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    val isDark = isSystemInDarkTheme()
    val sheetBgColor = if (isDark) Color(0xFF141418) else Color(0xFFFAFAFA)
    val cardColor = if (isDark) Color(0xFF1E1E24) else Color(0xFFFFFFFF)
    val cardBorder = if (isDark) Color(0xFF2C2C34) else Color(0xFFE8E8EE)
    val onBgColor = if (isDark) Color.White else Color.Black
    val secondaryTextColor = if (isDark) Color(0xFF8E8E98) else Color(0xFF666666)
    val primaryBlue = Color(0xFF5A75B3)
    val successGreen = Color(0xFF1DB954)

    var friends by remember { mutableStateOf<List<FriendUser>>(emptyList()) }
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<FriendUser>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var sendingUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var sentUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var failedUserIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isCopied by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        observeFriendsUseCase(null)
            .catch { }
            .collectLatest { list ->
                friends = list
            }
    }

    LaunchedEffect(searchQuery) {
        val clean = searchQuery.trim().removePrefix("@").trim()
        if (clean.isBlank()) {
            isSearching = false
            searchResults = emptyList()
            return@LaunchedEffect
        }
        isSearching = true
        delay(250)
        searchUsersUseCase(clean).onSuccess { found ->
            searchResults = found
            isSearching = false
        }.onFailure {
            isSearching = false
        }
    }

    val formattedShareText = when (target) {
        is ShareTarget.Media -> {
            val cleanYear = target.releaseYear.takeIf { it.isNotBlank() && it != "N/A" }.orEmpty()
            val yearSuffix = if (cleanYear.isNotBlank()) " ($cleanYear)" else ""
            val url = DeepLinkHandler.buildMediaShareUrl(
                mediaId = target.media.id,
                mediaType = target.media.mediaType,
                isMovie = target.media.isMovie,
                title = target.media.title,
                posterUrl = target.media.posterUrl,
                rating = target.media.rating,
                year = cleanYear
            )
            "🎬 ${target.media.title}$yearSuffix ⭐ ${target.media.rating}/10\n$url"
        }
        is ShareTarget.Profile -> {
            val handle = "@${target.username.trim().lowercase().replace(" ", "_")}"
            val url = DeepLinkHandler.buildProfileShareUrl(target.userId, target.username)
            stringResource(Res.string.share_profile_message, target.username, handle, url)
        }
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = sheetBgColor
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
        ) {
            // Sheet Title
            Text(
                text = when (target) {
                    is ShareTarget.Media -> stringResource(Res.string.share_movie_title)
                    is ShareTarget.Profile -> stringResource(Res.string.share_profile_title)
                },
                color = onBgColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Preview Card of what is being shared
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(cardColor)
                    .border(1.dp, cardBorder, RoundedCornerShape(18.dp))
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                when (target) {
                    is ShareTarget.Media -> {
                        AsyncImage(
                            model = target.media.posterUrl,
                            contentDescription = target.media.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .width(46.dp)
                                .height(66.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = target.media.title,
                                color = onBgColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFFC107),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = target.media.rating,
                                    color = secondaryTextColor,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (target.releaseYear.isNotBlank()) {
                                    Text(
                                        text = " • ${target.releaseYear}",
                                        color = secondaryTextColor,
                                        fontSize = 13.sp
                                    )
                                }
                            }
                        }
                    }

                    is ShareTarget.Profile -> {
                        val handle = "@${target.username.trim().lowercase().replace(" ", "_")}"
                        AsyncImage(
                            model = target.avatarUrl,
                            contentDescription = target.username,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, primaryBlue.copy(alpha = 0.45f), CircleShape)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = target.username,
                                color = onBgColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = handle,
                                color = secondaryTextColor,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick External Share & Copy Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Copy Info Button
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isCopied) successGreen.copy(alpha = 0.16f) else cardColor)
                        .border(
                            1.dp,
                            if (isCopied) successGreen.copy(alpha = 0.5f) else cardBorder,
                            RoundedCornerShape(14.dp)
                        )
                        .clickable {
                            clipboardManager.setText(AnnotatedString(formattedShareText))
                            isCopied = true
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isCopied) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = successGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(Res.string.share_copied_button),
                            color = successGreen,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Text(
                            text = stringResource(Res.string.share_copy_button),
                            color = onBgColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                // External Share via Apps Button
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(primaryBlue)
                        .clickable {
                            shareTextLauncher(formattedShareText)
                        }
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(Res.string.share_external_button),
                        color = Color.White,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // In-App Share Section
            Text(
                text = stringResource(Res.string.share_send_to_friends),
                color = onBgColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Search Bar for Users
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardColor)
                    .border(1.dp, cardBorder, RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp),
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
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = stringResource(Res.string.find_friends_search_hint),
                                color = secondaryTextColor,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OmniBasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = onBgColor, fontSize = 14.sp),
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
                    if (searchQuery.isNotEmpty()) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Clear",
                            tint = secondaryTextColor,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { searchQuery = "" }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            val displayedUsers = if (searchQuery.trim().isNotEmpty()) {
                searchResults
            } else {
                friends
            }.filterNot { user ->
                target is ShareTarget.Profile && user.uid == target.userId
            }

            if (isSearching) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = primaryBlue, modifier = Modifier.size(28.dp))
                }
            } else if (displayedUsers.isEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(cardColor)
                        .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .background(primaryBlue.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = primaryBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = if (searchQuery.trim().isNotEmpty()) {
                            stringResource(Res.string.find_friends_no_results)
                        } else {
                            stringResource(Res.string.profile_friends_empty)
                        },
                        color = secondaryTextColor,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(displayedUsers, key = { it.uid }) { user ->
                        val isSending = user.uid in sendingUserIds
                        val isSent = user.uid in sentUserIds
                        val isFailed = user.uid in failedUserIds
                        val handle = "@${user.username.trim().lowercase().replace(" ", "_")}"

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardColor)
                                .border(1.dp, cardBorder, RoundedCornerShape(16.dp))
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = user.avatarUrl,
                                contentDescription = user.username,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                            )

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.username,
                                    color = onBgColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = handle,
                                    color = secondaryTextColor,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            if (isSent) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(successGreen.copy(alpha = 0.16f))
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = null,
                                            tint = successGreen,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = stringResource(Res.string.share_sent_button),
                                            color = successGreen,
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            } else if (isSending) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(primaryBlue.copy(alpha = 0.65f))
                                        .padding(horizontal = 18.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                        color = Color.White
                                    )
                                }
                            } else {
                                val actionBg = if (isFailed) Color(0xFFE53935) else primaryBlue
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(actionBg)
                                        .clickable {
                                            if (user.uid in sendingUserIds || user.uid in sentUserIds) return@clickable
                                            sendingUserIds = sendingUserIds + user.uid
                                            failedUserIds = failedUserIds - user.uid
                                            shareDeliveryScope.launch {
                                                val result = when (target) {
                                                    is ShareTarget.Media -> {
                                                        shareMediaWithUserUseCase(user.uid, target.media)
                                                    }
                                                    is ShareTarget.Profile -> {
                                                        shareProfileWithUserUseCase(
                                                            recipientUserId = user.uid,
                                                            profileUserId = target.userId,
                                                            profileUsername = target.username,
                                                            profileAvatarUrl = target.avatarUrl
                                                        )
                                                    }
                                                }
                                                sendingUserIds = sendingUserIds - user.uid
                                                if (result.isSuccess) {
                                                    sentUserIds = sentUserIds + user.uid
                                                } else {
                                                    failedUserIds = failedUserIds + user.uid
                                                }
                                            }
                                        }
                                        .padding(horizontal = 16.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(
                                            if (isFailed) Res.string.try_again else Res.string.share_send_button
                                        ),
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
        }
    }
}
