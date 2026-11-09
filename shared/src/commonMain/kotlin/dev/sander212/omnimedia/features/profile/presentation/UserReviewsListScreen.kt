package dev.sander212.omnimedia.features.profile.presentation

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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.usecase.GetUserReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.RemoveUserReviewUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.ToggleReviewLikeUseCase
import dev.sander212.omnimedia.features.review.presentation.WriteReviewScreen
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

data class UserReviewsListScreen(
    val userId: String,
    val username: String = "",
    val isOwnProfile: Boolean = false
) : Screen {

    override val key: ScreenKey
        get() = "user_reviews_$userId"

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val getUserReviewsUseCase = koinInject<GetUserReviewsUseCase>()
        val toggleReviewLikeUseCase = koinInject<ToggleReviewLikeUseCase>()
        val removeUserReviewUseCase = koinInject<RemoveUserReviewUseCase>()
        val coroutineScope = rememberCoroutineScope()

        var reviews by remember { mutableStateOf<List<MediaReview>>(emptyList()) }
        var isLoading by remember { mutableStateOf(true) }
        var reviewToDelete by remember { mutableStateOf<MediaReview?>(null) }

        LaunchedEffect(userId) {
            isLoading = reviews.isEmpty()
            getUserReviewsUseCase(userId).onSuccess { loaded ->
                reviews = loaded
            }
            isLoading = false
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
        val primaryBlue = Color(0xFF5A75B3)

        if (reviewToDelete != null) {
            val target = reviewToDelete!!
            AlertDialog(
                onDismissRequest = { reviewToDelete = null },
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
                        onClick = {
                            reviewToDelete = null
                            reviews = reviews.filterNot {
                                it.mediaId == target.mediaId && it.mediaType == target.mediaType
                            }
                            coroutineScope.launch {
                                removeUserReviewUseCase.deleteReviewTextOnly(target.mediaId, target.mediaType)
                            }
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
                    TextButton(onClick = { reviewToDelete = null }) {
                        Text(
                            text = stringResource(Res.string.profile_cancel_button),
                            color = secondaryTextColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            )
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
                    if (item.mediaId == target.mediaId && item.mediaType == target.mediaType) {
                        item.copy(
                            isLikedByCurrentUser = optimisticLiked,
                            likesCount = optimisticCount
                        )
                    } else item
                }
                coroutineScope.launch {
                    toggleReviewLikeUseCase(
                        mediaId = target.mediaId,
                        mediaType = target.mediaType,
                        reviewAuthorId = target.userId
                    ).onSuccess { updated ->
                        reviews = reviews.map { item ->
                            if (item.mediaId == updated.mediaId && item.mediaType == updated.mediaType) {
                                updated
                            } else item
                        }
                    }
                }
            }
        }

        Scaffold(
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bgColor)
                        .padding(top = 48.dp, bottom = 16.dp, start = 16.dp, end = 24.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { navigator.pop() },
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape)
                            .size(40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = onBgColor
                        )
                    }
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (isOwnProfile) Res.string.profile_my_reviews else Res.string.user_profile_reviews
                            ),
                            color = onBgColor,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (username.isNotBlank()) {
                            Text(
                                text = username,
                                color = secondaryTextColor,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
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
                        CircularProgressIndicator(
                            modifier = Modifier.align(Alignment.Center),
                            color = primaryBlue
                        )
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
                                text = stringResource(
                                    if (isOwnProfile) Res.string.profile_reviews_empty else Res.string.user_profile_reviews_empty
                                ),
                                color = secondaryTextColor,
                                fontSize = 14.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    else -> {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(reviews, key = { "${it.mediaType.name}_${it.mediaId}" }) { review ->
                                UserReviewFullItemCard(
                                    review = review,
                                    cardColor = cardColor,
                                    onBgColor = onBgColor,
                                    secondaryTextColor = secondaryTextColor,
                                    primaryBlue = primaryBlue,
                                    onMediaClick = {
                                        val preview = MediaPreview(
                                            id = review.mediaId,
                                            title = review.mediaTitle,
                                            posterUrl = review.posterUrl,
                                            rating = review.rating.toString(),
                                            isMovie = review.mediaType == MediaType.MOVIE,
                                            mediaType = review.mediaType
                                        )
                                        navigator.push(MediaDetailScreen(preview))
                                    },
                                    onLikeClick = { handleToggleLike(review) },
                                    onEditClick = if (review.isOwnReview) {
                                        {
                                            val preview = MediaPreview(
                                                id = review.mediaId,
                                                title = review.mediaTitle,
                                                posterUrl = review.posterUrl,
                                                rating = review.rating.toString(),
                                                isMovie = review.mediaType == MediaType.MOVIE,
                                                mediaType = review.mediaType
                                            )
                                            navigator.push(
                                                WriteReviewScreen(
                                                    mediaPreview = preview,
                                                    releaseYear = review.mediaYear,
                                                    initialRating = review.rating,
                                                    initialText = review.text,
                                                    initialSpoilers = review.containsSpoilers
                                                )
                                            )
                                        }
                                    } else null,
                                    onDeleteClick = if (review.isOwnReview) {
                                        { reviewToDelete = review }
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
private fun UserReviewFullItemCard(
    review: MediaReview,
    cardColor: Color,
    onBgColor: Color,
    secondaryTextColor: Color,
    primaryBlue: Color,
    onMediaClick: () -> Unit,
    onLikeClick: () -> Unit,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    var spoilerRevealed by remember(review.id) { mutableStateOf(!review.containsSpoilers) }
    val likeActiveColor = Color(0xFFE53935)
    val canLike = !review.isOwnReview

    val typeLabel = when (review.mediaType) {
        MediaType.MOVIE -> "Movie"
        MediaType.SERIAL -> "Series"
        MediaType.ANIME -> "Anime"
    }
    val yearType = if (review.mediaYear.isNotBlank()) "${review.mediaYear} • $typeLabel" else typeLabel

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
                        text = review.mediaTitle,
                        color = onBgColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = yearType,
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

                    if (review.isOwnReview && onEditClick != null) {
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
                    }

                    if (review.isOwnReview && onDeleteClick != null) {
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
                        text = "${review.likesCount} ${stringResource(Res.string.profile_likes)}",
                        color = if (review.isLikedByCurrentUser) likeActiveColor else secondaryTextColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}
