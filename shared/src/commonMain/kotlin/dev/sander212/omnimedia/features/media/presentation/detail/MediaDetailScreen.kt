package dev.sander212.omnimedia.features.media.presentation.detail

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.Add
import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.core.ui.utils.mapErrorMessage

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TurnedInNot
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.features.friends.presentation.share.ShareBottomSheet
import dev.sander212.omnimedia.features.friends.presentation.share.ShareTarget
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.CastMember
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.presentation.actor.ActorDetailScreen
import dev.sander212.omnimedia.features.profile.presentation.navigateToUserProfile
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.domain.model.OmniRatingSummary
import dev.sander212.omnimedia.features.review.presentation.MediaReviewItemCard
import dev.sander212.omnimedia.features.review.presentation.MediaReviewsScreen
import dev.sander212.omnimedia.features.review.presentation.RatingNumberSelector
import dev.sander212.omnimedia.features.review.presentation.WriteReviewScreen
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

private val LibraryListType?.canRateAndReview: Boolean
    get() = this == LibraryListType.WATCHED ||
            this == LibraryListType.FAVORITES ||
            this == LibraryListType.DROPPED

data class MediaDetailScreen(val initialItem: MediaPreview) : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<MediaDetailScreenModel>()
        val state by screenModel.state.collectAsState()

        val snackbarHostState = remember { SnackbarHostState() }
        val removedFromListText = stringResource(Res.string.removed_from_list_success)
        val mappedError = state.error?.let { mapErrorMessage(it) }

        LaunchedEffect(initialItem.canonicalKey) {
            screenModel.onEvent(MediaDetailEvent.OnInit(initialItem))
        }

        LaunchedEffect(state.addSuccessMessage, mappedError) {
            state.addSuccessMessage?.let { msg ->
                val resolvedMsg = if (msg == "REMOVED_FROM_LIST") removedFromListText else msg
                snackbarHostState.showSnackbar(resolvedMsg)
                screenModel.onEvent(MediaDetailEvent.ClearMessages)
            }
            mappedError?.let {
                snackbarHostState.showSnackbar(it)
                screenModel.onEvent(MediaDetailEvent.ClearMessages)
            }
        }

        val item = state.mediaPreview ?: initialItem
        val bgColor = if (isSystemInDarkTheme()) Color(0xFF121212) else Color(0xFFFAFAFA)
        val isScreenLoading = state.isLoading || state.mediaPreview?.id != initialItem.id
        var isShareSheetVisible by remember { mutableStateOf(false) }

        if (isShareSheetVisible) {
            ShareBottomSheet(
                target = ShareTarget.Media(
                    media = item,
                    releaseYear = state.detail?.releaseYear ?: ""
                ),
                onDismiss = { isShareSheetVisible = false }
            )
        }

        if (state.isAddSheetVisible) {
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { screenModel.onEvent(MediaDetailEvent.SetAddSheetVisibility(false)) },
                sheetState = sheetState,
                containerColor = bgColor
            ) {
                LibraryListSelectionSheet(
                    isAdding = state.isAddingToList,
                    currentListType = state.addedToListType,
                    currentUserRating = state.omniRating.currentUserRating,
                    onListSelected = { listType ->
                        screenModel.onEvent(MediaDetailEvent.OnConfirmAddToList(listType))
                    },
                    onQuickRateSelected = { rating ->
                        screenModel.onEvent(MediaDetailEvent.OnQuickRateSelected(rating))
                    },
                    onRemoveClicked = {
                        screenModel.onEvent(MediaDetailEvent.OnRemoveFromList)
                    },
                    onDoneClicked = {
                        screenModel.onEvent(MediaDetailEvent.SetAddSheetVisibility(false))
                    }
                )
            }
        }

        Scaffold(
            containerColor = bgColor,
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { paddingValues ->
            if (isScreenLoading) {
                MediaDetailSkeleton(
                    bgColor = bgColor,
                    bottomPadding = paddingValues.calculateBottomPadding(),
                    onBackClick = { navigator.pop() }
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = paddingValues.calculateBottomPadding())
                        .verticalScroll(rememberScrollState())
                ) {
                    HeaderSection(
                        item = item,
                        detail = state.detail,
                        isLoading = state.isLoading,
                        omniRating = state.omniRating,
                        bgColor = bgColor,
                        onBackClick = { navigator.pop() },
                        onShareClick = { isShareSheetVisible = true }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    ActionButtonsSection(
                        screenModel = screenModel,
                        trailerKey = state.detail?.trailerKey,
                        addedToListType = state.addedToListType,
                        hasExistingReview = !state.omniRating.currentUserReview?.text.isNullOrBlank(),
                        onWriteReviewClick = {
                            navigator.push(
                                WriteReviewScreen(
                                    mediaPreview = item,
                                    releaseYear = state.detail?.releaseYear ?: "",
                                    initialRating = state.omniRating.currentUserRating,
                                    initialText = state.omniRating.currentUserReview?.text,
                                    initialSpoilers = state.omniRating.currentUserReview?.containsSpoilers
                                )
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    GenresSection(genres = state.detail?.genres ?: emptyList())

                    Spacer(modifier = Modifier.height(24.dp))

                    SynopsisSection(
                        overview = state.detail?.overview,
                        isLoading = state.isLoading,
                        onRetry = { screenModel.onEvent(MediaDetailEvent.OnRetryClicked) }
                    )

                    Spacer(modifier = Modifier.height(24.dp))

                    CastSection(
                        cast = state.detail?.cast ?: emptyList(),
                        onActorClick = { member ->
                            if (member.id > 0) {
                                navigator.push(
                                    ActorDetailScreen(
                                        actorId = member.id,
                                        initialName = member.name,
                                        initialImageUrl = member.imageUrl
                                    )
                                )
                            }
                        }
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    ReviewsSection(
                        reviews = state.reviews,
                        onSeeAllClick = {
                            navigator.push(
                                MediaReviewsScreen(
                                    mediaPreview = item,
                                    initialReviews = state.reviews
                                )
                            )
                        },
                        onReviewAuthorClick = { review ->
                            if (!review.isOwnReview && review.userId.isNotBlank()) {
                                navigator.navigateToUserProfile(
                                    userId = review.userId,
                                    initialUsername = review.username,
                                    initialAvatarUrl = review.userAvatarUrl
                                )
                            }
                        },
                        onLikeReview = { review ->
                            screenModel.onEvent(MediaDetailEvent.OnToggleReviewLike(review))
                        },
                        onEditOwnReview = { review ->
                            navigator.push(
                                WriteReviewScreen(
                                    mediaPreview = item,
                                    releaseYear = state.detail?.releaseYear ?: review.mediaYear,
                                    initialRating = review.rating,
                                    initialText = review.text,
                                    initialSpoilers = review.containsSpoilers
                                )
                            )
                        },
                        onDeleteOwnReview = {
                            screenModel.onEvent(MediaDetailEvent.OnDeleteOwnReview)
                        }
                    )

                    Spacer(modifier = Modifier.height(40.dp))
                }
            }
        }
    }
}

@Composable
private fun MediaDetailSkeleton(
    bgColor: Color,
    bottomPadding: androidx.compose.ui.unit.Dp,
    onBackClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val baseColor = if (isDark) Color(0xFF1E1E26) else Color(0xFFE6E6EC)
    val highlightColor = if (isDark) Color(0xFF2E2E3A) else Color(0xFFF3F3F8)

    val transition = rememberInfiniteTransition()
    val translateAnim by transition.animateFloat(
        initialValue = -400f,
        targetValue = 1200f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1150, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        )
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(baseColor, highlightColor, baseColor),
        start = Offset(translateAnim, translateAnim * 0.4f),
        end = Offset(translateAnim + 380f, (translateAnim + 380f) * 0.4f)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding)
            .verticalScroll(rememberScrollState())
    ) {
        // Header Skeleton
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(395.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(shimmerBrush)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(320.dp)
                    .background(Brush.verticalGradient(colors = listOf(Color.Transparent, bgColor), startY = 120f))
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(top = 12.dp, start = 16.dp, end = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OmniBackButton(
                    onClick = onBackClick,
                    containerColor = Color.Black.copy(alpha = 0.5f),
                    contentColor = Color.White,
                    borderColor = Color.White.copy(alpha = 0.16f)
                )
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.35f))
                )
            }

            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 24.dp)
                    .fillMaxWidth(),
                verticalAlignment = Alignment.Bottom
            ) {
                Box(
                    modifier = Modifier
                        .width(120.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(16.dp))
                        .background(shimmerBrush)
                )

                Spacer(modifier = Modifier.width(16.dp))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.85f)
                            .height(26.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(shimmerBrush)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.55f)
                            .height(15.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmerBrush)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            modifier = Modifier
                                .width(86.dp)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(shimmerBrush)
                        )
                        Box(
                            modifier = Modifier
                                .width(86.dp)
                                .height(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(shimmerBrush)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Action Buttons Skeleton
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(shimmerBrush)
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(60.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(shimmerBrush)
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(25.dp))
                    .background(shimmerBrush)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Genres Skeleton
        Row(
            modifier = Modifier.padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf(86.dp, 114.dp, 94.dp).forEach { width ->
                Box(
                    modifier = Modifier
                        .width(width)
                        .height(34.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(shimmerBrush)
                )
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Synopsis Skeleton
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shimmerBrush)
            )
            Spacer(modifier = Modifier.height(12.dp))
            listOf(1f, 0.96f, 0.9f, 0.65f).forEach { fraction ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth(fraction)
                        .height(14.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )
                Spacer(modifier = Modifier.height(8.dp))
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Cast Skeleton
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Box(
                modifier = Modifier
                    .width(80.dp)
                    .height(22.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(shimmerBrush)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                repeat(4) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.width(80.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(shimmerBrush)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Box(
                            modifier = Modifier
                                .width(64.dp)
                                .height(12.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(shimmerBrush)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(46.dp)
                                .height(10.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(shimmerBrush)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Reviews Section Skeleton
        Column(modifier = Modifier.padding(horizontal = 24.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .width(160.dp)
                        .height(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(shimmerBrush)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(shimmerBrush)
            )
        }

        Spacer(modifier = Modifier.height(40.dp))
    }
}

@Composable
fun LibraryListSelectionSheet(
    isAdding: Boolean,
    currentListType: LibraryListType?,
    currentUserRating: Int?,
    onListSelected: (LibraryListType) -> Unit,
    onQuickRateSelected: (Int) -> Unit,
    onRemoveClicked: () -> Unit,
    onDoneClicked: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val itemBgColor = if (isDark) Color(0xFF1E1E1E) else Color(0xFFF5F5F5)
    val onSurface = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF8E8E93) else Color(0xFF666666)
    val primaryBlue = Color(0xFF5A75B3)
    val canRate = currentListType.canRateAndReview

    data class SheetOption(
        val type: LibraryListType,
        val titleRes: org.jetbrains.compose.resources.StringResource,
        val icon: androidx.compose.ui.graphics.vector.ImageVector,
        val color: Color
    )

    val options = listOf(
        SheetOption(LibraryListType.FAVORITES, Res.string.library_list_favorites, Icons.Default.Favorite, Color(0xFF5C6BC0)),
        SheetOption(LibraryListType.PLAN_TO_WATCH, Res.string.library_list_plan_to_watch, Icons.Default.TurnedInNot, if (isDark) Color.White else Color.Black),
        SheetOption(LibraryListType.WATCHED, Res.string.library_list_watched, Icons.Default.CheckCircle, Color(0xFF43A047)),
        SheetOption(LibraryListType.DROPPED, Res.string.library_list_dropped, Icons.Outlined.Cancel, Color(0xFFE53935))
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        Text(
            text = stringResource(Res.string.library_choose_list),
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold,
            color = onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))

        if (isAdding) {
            Box(
                modifier = Modifier.fillMaxWidth().height(180.dp),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            options.forEach { option ->
                val isSelected = option.type == currentListType
                val currentBgColor = if (isSelected) option.color.copy(alpha = 0.14f) else itemBgColor
                val borderColor = if (isSelected) option.color.copy(alpha = 0.6f) else Color.Transparent

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(currentBgColor)
                        .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                        .clickable { onListSelected(option.type) }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(option.color.copy(alpha = 0.15f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = option.icon,
                                contentDescription = null,
                                tint = option.color,
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Text(
                            text = stringResource(option.titleRes),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = onSurface
                        )
                    }

                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
                                .background(option.color, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = if (option.color == Color.White) Color.Black else Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(itemBgColor)
                    .padding(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.review_rate_after_add_title),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (canRate) onSurface else secondaryText
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (canRate) {
                                stringResource(Res.string.review_rate_after_add_subtitle)
                            } else {
                                stringResource(Res.string.review_rate_locked_subtitle)
                            },
                            fontSize = 12.sp,
                            color = secondaryText
                        )
                    }
                    if (canRate && currentUserRating != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .background(primaryBlue.copy(alpha = 0.18f), RoundedCornerShape(10.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = Color(0xFFFFC107),
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "$currentUserRating/10",
                                    color = onSurface,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                RatingNumberSelector(
                    selectedRating = currentUserRating,
                    onRatingSelected = onQuickRateSelected,
                    enabled = canRate
                )
            }

            if (currentListType != null) {
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFE53935).copy(alpha = 0.1f))
                        .clickable { onRemoveClicked() }
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(Color(0xFFE53935).copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = null,
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Text(
                        text = stringResource(Res.string.remove_from_list),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFE53935)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onDoneClicked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(containerColor = primaryBlue)
            ) {
                Text(
                    text = stringResource(Res.string.review_done_button),
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HeaderSection(
    item: MediaPreview,
    detail: MediaDetail?,
    isLoading: Boolean,
    omniRating: OmniRatingSummary,
    bgColor: Color,
    onBackClick: () -> Unit,
    onShareClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val badgeBgColor = if (isDark) Color(0xFF1E1E26) else Color(0xFFEEEEF4)
    val primaryBlue = Color(0xFF5A75B3)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(395.dp)
    ) {
        AsyncImage(
            model = item.posterUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(320.dp)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .background(Brush.verticalGradient(colors = listOf(Color.Transparent, bgColor), startY = 140f))
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(top = 12.dp, start = 16.dp, end = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OmniBackButton(
                onClick = onBackClick,
                containerColor = Color.Black.copy(alpha = 0.5f),
                contentColor = Color.White,
                borderColor = Color.White.copy(alpha = 0.16f)
            )
            IconButton(
                onClick = onShareClick,
                modifier = Modifier.background(Color.Black.copy(alpha = 0.5f), CircleShape).size(44.dp)
            ) {
                Icon(
                    Icons.Outlined.Share,
                    contentDescription = stringResource(Res.string.common_share),
                    tint = Color.White
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 24.dp)
                .fillMaxWidth(),
            verticalAlignment = Alignment.Bottom
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .width(120.dp)
                    .aspectRatio(2f / 3f)
                    .clip(RoundedCornerShape(16.dp))
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f).padding(bottom = 4.dp)) {
                Text(
                    text = item.title,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(6.dp))

                if (detail != null) {
                    val yearPart = detail.releaseYear.takeIf { it.isNotBlank() && it != "N/A" }
                    val directorPart = detail.director?.takeIf { it.isNotBlank() }?.let {
                        stringResource(Res.string.directed_by, it)
                    }
                    val metaLine = listOfNotNull(yearPart, directorPart).joinToString(" • ")
                    if (metaLine.isNotBlank()) {
                        Text(
                            text = metaLine,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                } else if (isLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                }

                Spacer(modifier = Modifier.height(10.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // 1. TMDb Rating Badge
                    Column(
                        modifier = Modifier
                            .background(badgeBgColor, RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "TMDb Rating",
                                tint = Color(0xFFFFC107),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = item.rating,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(Res.string.review_tmdb_label),
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "(${detail?.voteCount ?: 0})",
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    // 2. Omni App Rating Badge
                    Column(
                        modifier = Modifier
                            .background(primaryBlue.copy(alpha = 0.16f), RoundedCornerShape(12.dp))
                            .border(1.dp, primaryBlue.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = "Omni Rating",
                                tint = primaryBlue,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = omniRating.formattedAverage,
                                color = MaterialTheme.colorScheme.onBackground,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(Res.string.review_omni_label),
                                color = primaryBlue,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "(${omniRating.voteCount})",
                            color = primaryBlue.copy(alpha = 0.85f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }

                if (omniRating.currentUserRating != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(Res.string.review_your_rating_badge, omniRating.currentUserRating),
                        color = Color(0xFF1DB954),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun ActionButtonsSection(
    screenModel: MediaDetailScreenModel,
    trailerKey: String?,
    addedToListType: LibraryListType?,
    hasExistingReview: Boolean,
    onWriteReviewClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val surfaceColor = if (isDark) Color(0xFF2A2A35) else Color(0xFFE5E5EA)
    val onSurfaceColor = if (isDark) Color.White else Color.Black

    val uriHandler = LocalUriHandler.current

    val canRate = addedToListType.canRateAndReview

    val buttonText = when (addedToListType) {
        LibraryListType.FAVORITES -> stringResource(Res.string.library_list_favorites)
        LibraryListType.PLAN_TO_WATCH -> stringResource(Res.string.library_list_plan_to_watch)
        LibraryListType.WATCHED -> stringResource(Res.string.library_list_watched)
        LibraryListType.DROPPED -> stringResource(Res.string.library_list_dropped)
        null -> stringResource(Res.string.add_to_list)
    }

    val buttonIcon = when (addedToListType) {
        LibraryListType.FAVORITES -> Icons.Default.Favorite
        LibraryListType.PLAN_TO_WATCH -> Icons.Default.TurnedInNot
        LibraryListType.WATCHED -> Icons.Default.CheckCircle
        LibraryListType.DROPPED -> Icons.Outlined.Cancel
        null -> Icons.Default.Add
    }

    val targetButtonBgColor = when (addedToListType) {
        LibraryListType.FAVORITES -> Color(0xFF5C6BC0)
        LibraryListType.PLAN_TO_WATCH -> if (isDark) Color.White else Color.Black
        LibraryListType.WATCHED -> Color(0xFF43A047)
        LibraryListType.DROPPED -> Color(0xFFE53935)
        null -> MaterialTheme.colorScheme.primary
    }

    val targetButtonContentColor = when (addedToListType) {
        LibraryListType.PLAN_TO_WATCH -> if (isDark) Color.Black else Color.White
        LibraryListType.FAVORITES,
        LibraryListType.WATCHED,
        LibraryListType.DROPPED -> Color.White
        null -> MaterialTheme.colorScheme.onPrimary
    }

    val buttonBgColor = animateColorAsState(
        targetValue = targetButtonBgColor,
        label = "addListButtonBg"
    ).value
    val buttonTextColor = animateColorAsState(
        targetValue = targetButtonContentColor,
        label = "addListButtonContent"
    ).value

    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Button(
                onClick = { screenModel.onEvent(MediaDetailEvent.SetAddSheetVisibility(true)) },
                modifier = Modifier.weight(1f).height(60.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = buttonBgColor,
                    contentColor = buttonTextColor
                )
            ) {
                Icon(
                    imageVector = buttonIcon,
                    contentDescription = null,
                    tint = buttonTextColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = buttonText,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp,
                    color = buttonTextColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Button(
                onClick = {
                    if (trailerKey != null) {
                        runCatching {
                            uriHandler.openUri("https://www.youtube.com/watch?v=$trailerKey")
                        }
                    }
                },
                modifier = Modifier.weight(1f).height(60.dp),
                shape = RoundedCornerShape(25.dp),
                colors = ButtonDefaults.buttonColors(containerColor = surfaceColor),
                enabled = trailerKey != null
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, tint = if (trailerKey != null) onSurfaceColor else Color.Gray)
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(Res.string.trailer), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = if (trailerKey != null) onSurfaceColor else Color.Gray)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onWriteReviewClick,
            enabled = canRate,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(25.dp),
            colors = ButtonDefaults.buttonColors(containerColor = surfaceColor)
        ) {
            val contentTint = if (canRate) onSurfaceColor else Color.Gray
            Icon(Icons.Outlined.Edit, contentDescription = null, tint = contentTint, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            val labelRes = if (hasExistingReview) Res.string.review_edit_title else Res.string.write_review
            Text(stringResource(labelRes), fontWeight = FontWeight.SemiBold, fontSize = 15.sp, color = contentTint)
        }
    }
}

@Composable
fun GenresSection(genres: List<String>) {
    if (genres.isEmpty()) return

    val chipColor = if (isSystemInDarkTheme()) Color(0xFF2A2A35) else Color(0xFFE5E5EA)

    LazyRow(
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(genres) { genre ->
            Box(
                modifier = Modifier
                    .background(chipColor, RoundedCornerShape(16.dp))
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Text(
                    text = genre,
                    color = MaterialTheme.colorScheme.onBackground,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun SynopsisSection(
    overview: String?,
    isLoading: Boolean,
    onRetry: () -> Unit
) {
    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        Text(
            text = stringResource(Res.string.synopsis),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(8.dp))

        when {
            isLoading -> {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
            overview == null -> {
                Text(
                    text = stringResource(Res.string.error_loading),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f),
                    fontSize = 14.sp
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRetry,
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        text = stringResource(Res.string.try_again),
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
            else -> {
                val displaySynopsis = if (
                    overview.isBlank() ||
                    overview.trim().equals("Synopsis is not available.", ignoreCase = true) ||
                    overview.trim().equals("Опис відсутній.", ignoreCase = true)
                ) {
                    stringResource(Res.string.synopsis_empty)
                } else {
                    overview
                }

                Text(
                    text = displaySynopsis,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f),
                    fontSize = 15.sp,
                    lineHeight = 22.sp
                )
            }
        }
    }
}

@Composable
fun CastSection(
    cast: List<CastMember>,
    onActorClick: (CastMember) -> Unit
) {
    if (cast.isEmpty()) return

    val placeholderBg = if (isSystemInDarkTheme()) Color(0xFF2A2A35) else Color(0xFFE5E5EA)

    Column {
        Text(
            text = stringResource(Res.string.cast),
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(cast) { member ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(84.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = member.id > 0) { onActorClick(member) }
                        .padding(vertical = 4.dp, horizontal = 2.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .background(placeholderBg, CircleShape)
                            .clip(CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (member.imageUrl != null) {
                            AsyncImage(
                                model = member.imageUrl,
                                contentDescription = member.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                                error = rememberVectorPainter(Icons.Default.Person)
                            )
                        } else {
                            Icon(Icons.Default.Person, contentDescription = null, tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f), modifier = Modifier.size(32.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = member.name,
                        color = MaterialTheme.colorScheme.onBackground,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (member.role.isNotBlank()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = member.role,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ReviewsSection(
    reviews: List<MediaReview>,
    onSeeAllClick: () -> Unit,
    onReviewAuthorClick: (MediaReview) -> Unit,
    onLikeReview: (MediaReview) -> Unit,
    onEditOwnReview: (MediaReview) -> Unit,
    onDeleteOwnReview: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val cardColor = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val onBgColor = if (isDark) Color.White else Color.Black
    val secondaryText = if (isDark) Color(0xFF9E9EA8) else Color(0xFF666666)
    val primaryBlue = Color(0xFF5A75B3)

    Column(modifier = Modifier.padding(horizontal = 24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(Res.string.review_section_title),
                color = onBgColor,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(Res.string.review_see_all),
                color = primaryBlue,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onSeeAllClick() }
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (reviews.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(cardColor, RoundedCornerShape(16.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(Res.string.review_empty_media),
                    color = secondaryText,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            reviews.take(3).forEach { review ->
                MediaReviewItemCard(
                    review = review,
                    cardColor = cardColor,
                    onBgColor = onBgColor,
                    secondaryText = secondaryText,
                    primaryBlue = primaryBlue,
                    onUserClick = if (!review.isOwnReview && review.userId.isNotBlank()) {
                        { onReviewAuthorClick(review) }
                    } else null,
                    onLikeClick = { onLikeReview(review) },
                    onEditClick = if (review.isOwnReview) {
                        { onEditOwnReview(review) }
                    } else null,
                    onDeleteClick = if (review.isOwnReview) onDeleteOwnReview else null
                )
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}
