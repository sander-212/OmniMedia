package dev.sander212.omnimedia.features.review.presentation

import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.core.utils.AvatarUrlUtils

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.OmniReviewCardsSkeleton
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.profile.presentation.navigateToUserProfile
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.usecase.GetMediaReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.RemoveUserReviewUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.ToggleReviewLikeUseCase
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.profile_cancel_button
import omnimedia.shared.generated.resources.profile_likes
import omnimedia.shared.generated.resources.review_delete_confirm_button
import omnimedia.shared.generated.resources.review_delete_confirm_message
import omnimedia.shared.generated.resources.review_delete_title
import omnimedia.shared.generated.resources.review_empty_media
import omnimedia.shared.generated.resources.review_see_all
import omnimedia.shared.generated.resources.review_spoiler_warning
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

class MediaReviewsScreen(
    val mediaPreview: MediaPreview,
    initialReviews: List<MediaReview> = emptyList()
) : Screen {
    override val key: ScreenKey = uniqueScreenKey
    val initialReviews: ArrayList<MediaReview> = ArrayList(initialReviews)
    private var cachedReviews: List<MediaReview>? = null
    private var awaitingEditRefresh: Boolean = false

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val getMediaReviewsUseCase = koinInject<GetMediaReviewsUseCase>()
        val toggleReviewLikeUseCase = koinInject<ToggleReviewLikeUseCase>()
        val removeUserReviewUseCase = koinInject<RemoveUserReviewUseCase>()
        val coroutineScope = rememberCoroutineScope()

        var reviews by remember { mutableStateOf<List<MediaReview>>(cachedReviews ?: initialReviews) }
        var isLoading by remember { mutableStateOf(awaitingEditRefresh || reviews.isEmpty()) }

        LaunchedEffect(mediaPreview.reviewKey) {
            getMediaReviewsUseCase(mediaPreview.id, mediaPreview.mediaType, mediaPreview.isMovie)
                .onSuccess { (_, loadedReviews) ->
                    cachedReviews = loadedReviews
                    reviews = loadedReviews
                }
            awaitingEditRefresh = false
            isLoading = false
        }

        val handleToggleLike: (MediaReview) -> Unit = { target ->
            if (!target.isOwnReview) {
                val optimisticLiked = !target.isLikedByCurrentUser
                val optimisticCount = if (optimisticLiked) {
                    target.likesCount + 1
                } else {
                    (target.likesCount - 1).coerceAtLeast(0)
                }
                reviews = reviews.map { item ->
                    if (item.userId == target.userId) {
                        item.copy(
                            isLikedByCurrentUser = optimisticLiked,
                            likesCount = optimisticCount
                        )
                    } else item
                }.also { cachedReviews = it }
                coroutineScope.launch {
                    toggleReviewLikeUseCase(
                        mediaId = target.mediaId,
                        mediaType = target.mediaType,
                        reviewAuthorId = target.userId,
                        isMovie = target.isMovie
                    ).onSuccess { updated ->
                        reviews = reviews.map { item ->
                            if (item.userId == updated.userId) updated else item
                        }.also { cachedReviews = it }
                    }.onFailure {
                        reviews = reviews.map { item ->
                            if (item.userId == target.userId) target else item
                        }.also { cachedReviews = it }
                    }
                }
            }
        }

        val handleDeleteOwnReview: (MediaReview) -> Unit = { target ->
            if (target.isOwnReview) {
                reviews = reviews.filterNot { it.userId == target.userId }.also { cachedReviews = it }
                coroutineScope.launch {
                    removeUserReviewUseCase.deleteReviewTextOnly(
                        mediaId = target.mediaId,
                        mediaType = target.mediaType,
                        isMovie = target.isMovie
                    )
                }
            }
        }

        val handleEditOwnReview: (MediaReview) -> Unit = { target ->
            if (target.isOwnReview) {
                awaitingEditRefresh = true
                navigator.push(
                    WriteReviewScreen(
                        mediaPreview = mediaPreview,
                        releaseYear = target.mediaYear,
                        initialRating = target.rating,
                        initialText = target.text,
                        initialSpoilers = target.containsSpoilers
                    )
                )
            }
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryText = if (isDark) Color(0xFF9E9EA8) else Color(0xFF666666)
        val primaryBlue = Color(0xFF5A75B3)

        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bgColor)
                        .statusBarsPadding()
                        .padding(top = 12.dp, bottom = 16.dp, start = 16.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OmniBackButton(onClick = { navigator.pop() })
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.review_see_all),
                            color = MaterialTheme.colorScheme.onBackground,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = mediaPreview.title,
                            color = secondaryText,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            containerColor = bgColor
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                when {
                    isLoading -> {
                        OmniReviewCardsSkeleton()
                    }
                    reviews.isEmpty() -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 20.dp)
                                .background(cardColor, RoundedCornerShape(16.dp))
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(Res.string.review_empty_media),
                                color = secondaryText,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(reviews, key = { it.id }) { review ->
                                MediaReviewItemCard(
                                    review = review,
                                    cardColor = cardColor,
                                    onBgColor = onBgColor,
                                    secondaryText = secondaryText,
                                    primaryBlue = primaryBlue,
                                    onUserClick = if (!review.isOwnReview && review.userId.isNotBlank()) {
                                        {
                                            navigator.navigateToUserProfile(
                                                userId = review.userId,
                                                initialUsername = review.username,
                                                initialAvatarUrl = review.userAvatarUrl
                                            )
                                        }
                                    } else null,
                                    onLikeClick = { handleToggleLike(review) },
                                    onEditClick = if (review.isOwnReview) {
                                        { handleEditOwnReview(review) }
                                    } else null,
                                    onDeleteClick = if (review.isOwnReview) {
                                        { handleDeleteOwnReview(review) }
                                    } else null
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MediaReviewItemCard(
    review: MediaReview,
    cardColor: Color,
    onBgColor: Color,
    secondaryText: Color,
    primaryBlue: Color,
    onUserClick: (() -> Unit)? = null,
    onLikeClick: (() -> Unit)? = null,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    var spoilerRevealed by remember(review.id) { mutableStateOf(!review.containsSpoilers) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val ratingColor = when {
        review.rating >= 7 -> Color(0xFF1DB954)
        review.rating >= 5 -> Color(0xFFF59E0B)
        else -> Color(0xFFE53935)
    }

    val likeActiveColor = Color(0xFFE53935)
    val canLike = !review.isOwnReview && onLikeClick != null

    if (showDeleteConfirm && onDeleteClick != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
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
                    color = secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteClick()
                    },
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
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text(
                        text = stringResource(Res.string.profile_cancel_button),
                        color = secondaryText,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(cardColor, RoundedCornerShape(16.dp))
            .then(
                if (onUserClick != null) {
                    Modifier.clickable { onUserClick() }
                } else {
                    Modifier
                }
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
                modifier = Modifier.weight(1f, fill = false)
            ) {
                val avatarModel = review.userAvatarUrl?.takeIf { it.isNotBlank() }
                    ?: AvatarUrlUtils.buildFallbackAvatarUrl(review.username)
                AsyncImage(
                    model = avatarModel,
                    contentDescription = review.username,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = review.username,
                    color = onBgColor,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .background(ratingColor, RoundedCornerShape(8.dp))
                        .padding(horizontal = 9.dp, vertical = 4.dp)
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
                            text = "${review.rating}/10",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (review.isOwnReview && onEditClick != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(primaryBlue.copy(alpha = 0.16f))
                            .clickable { onEditClick() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Edit,
                            contentDescription = "Edit Review",
                            tint = primaryBlue,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                if (review.isOwnReview && onDeleteClick != null) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFE53935).copy(alpha = 0.14f))
                            .clickable { showDeleteConfirm = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Delete Review",
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(16.dp)
                        )
                    }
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
                color = secondaryText,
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
            val pillBgColor = when {
                review.isLikedByCurrentUser -> likeActiveColor.copy(alpha = 0.14f)
                else -> secondaryText.copy(alpha = 0.1f)
            }
            val iconTint = when {
                review.isLikedByCurrentUser -> likeActiveColor
                else -> secondaryText
            }

            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(pillBgColor)
                    .then(
                        if (canLike) {
                            Modifier.clickable { onLikeClick?.invoke() }
                        } else {
                            Modifier
                        }
                    )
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
                    text = "${review.likesCount} ${stringResource(Res.string.profile_likes)}",
                    color = if (review.isLikedByCurrentUser) likeActiveColor else secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
