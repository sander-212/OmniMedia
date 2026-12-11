package dev.sander212.omnimedia.features.home.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.rememberVectorPainter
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
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.core.deeplink.DeepLinkDestination
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler
import dev.sander212.omnimedia.core.ui.components.MediaPosterRatingBadges
import dev.sander212.omnimedia.core.ui.components.OmniBottomBar
import dev.sander212.omnimedia.core.ui.components.OmniHomeSectionsSkeleton
import dev.sander212.omnimedia.features.discover.presentation.DiscoverScreen
import dev.sander212.omnimedia.features.friends.domain.model.FriendRequestStatus
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveMailNotificationsUseCase
import dev.sander212.omnimedia.features.friends.presentation.mail.MailScreen
import dev.sander212.omnimedia.features.library.presentation.LibraryScreen
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.media.presentation.list.MediaListScreen
import dev.sander212.omnimedia.features.party.presentation.PartyModeScreen
import dev.sander212.omnimedia.features.profile.presentation.ProfileScreen
import dev.sander212.omnimedia.features.profile.presentation.navigateToUserProfile
import dev.sander212.omnimedia.features.search.presentation.SearchScreen
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.common_inbox
import omnimedia.shared.generated.resources.error_loading
import omnimedia.shared.generated.resources.home_anime
import omnimedia.shared.generated.resources.home_movie
import omnimedia.shared.generated.resources.home_serial
import omnimedia.shared.generated.resources.see_all
import omnimedia.shared.generated.resources.try_again
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject
import kotlinx.coroutines.launch

class HomeScreen : Screen {
    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<HomeScreenModel>()
        val state by screenModel.state.collectAsState()
        val observeMailUseCase = koinInject<ObserveMailNotificationsUseCase>()
        val currentUid = Firebase.auth.currentUser?.uid
        val mailNotificationsFlow = remember(currentUid) { observeMailUseCase() }
        val mailNotifications by mailNotificationsFlow.collectAsState(initial = emptyList())
        val hasUnreadOrPendingMail = mailNotifications.any {
            !it.isRead || it.status == FriendRequestStatus.PENDING
        }

        val pagerState = rememberPagerState(initialPage = 0, pageCount = { 5 })
        val coroutineScope = rememberCoroutineScope()
        val tabSessionKey = "${this@HomeScreen.key}_${currentUid ?: "anon"}"
        val searchScreen = remember(tabSessionKey) { SearchScreen(tabSessionKey) }
        val discoverScreen = remember(tabSessionKey) { DiscoverScreen(tabSessionKey) }
        val libraryScreen = remember(tabSessionKey) { LibraryScreen(tabSessionKey) }
        val profileScreen = remember(tabSessionKey) { ProfileScreen(tabSessionKey) }
        LaunchedEffect(tabSessionKey) {
            screenModel.registerChildTabScreens(
                listOf(searchScreen, discoverScreen, libraryScreen, profileScreen)
            )
        }
        val pendingHomeTab by DeepLinkHandler.pendingHomeTab.collectAsState()

        LaunchedEffect(pendingHomeTab) {
            val targetTab = pendingHomeTab ?: return@LaunchedEffect
            DeepLinkHandler.consumeHomeTab()
            pagerState.animateScrollToPage(targetTab.coerceIn(0, 4))
        }

        // Intercept system back / edge-back swipe on all main tabs:
        // - On Search / Discover / Library / Profile -> navigate to Home tab (page 0)
        // - On Home tab -> consume gesture so edge swipe doesn't close the app
        BackHandler(enabled = !navigator.canPop) {
            if (pagerState.currentPage != 0) {
                coroutineScope.launch {
                    pagerState.animateScrollToPage(0)
                }
            }
        }

        Scaffold(
            bottomBar = {
                OmniBottomBar(
                    selectedTab = pagerState.targetPage,
                    onTabSelected = { index ->
                        coroutineScope.launch {
                            pagerState.animateScrollToPage(index)
                        }
                    }
                )
            },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            containerColor = if (isSystemInDarkTheme()) Color(0xFF121212) else Color(0xFFFAFAFA)
        ) { paddingValues ->
            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(bottom = paddingValues.calculateBottomPadding())
            ) { page ->
                Box(modifier = Modifier.fillMaxSize()) {
                    when (page) {
                        0 -> {
                            if (state.isLoading) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    HomeTopBar(
                                        hasBadge = hasUnreadOrPendingMail,
                                        onMailClick = { navigator.push(MailScreen()) }
                                    )
                                    Spacer(modifier = Modifier.height(24.dp))
                                    OmniHomeSectionsSkeleton()
                                }
                            } else if (state.error != null) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                ) {
                                    HomeTopBar(
                                        hasBadge = hasUnreadOrPendingMail,
                                        onMailClick = { navigator.push(MailScreen()) }
                                    )
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 24.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = stringResource(Res.string.error_loading),
                                                color = MaterialTheme.colorScheme.onBackground
                                            )
                                            Spacer(modifier = Modifier.height(12.dp))
                                            Button(onClick = { screenModel.onEvent(HomeEvent.OnRetryClicked) }) {
                                                Text(stringResource(Res.string.try_again))
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .statusBarsPadding()
                                        .verticalScroll(rememberScrollState())
                                ) {
                                    HomeTopBar(
                                        hasBadge = hasUnreadOrPendingMail,
                                        onMailClick = { navigator.push(MailScreen()) }
                                    )

                                    Spacer(modifier = Modifier.height(24.dp))

                                    if (state.movies.isNotEmpty()) {
                                        MediaSection(
                                            title = stringResource(Res.string.home_movie),
                                            items = state.movies,
                                            onItemClick = { navigator.push(MediaDetailScreen(it)) },
                                            onSeeAllClick = { navigator.push(MediaListScreen(MediaType.MOVIE)) }
                                        )
                                    }
                                    if (state.serials.isNotEmpty()) {
                                        MediaSection(
                                            title = stringResource(Res.string.home_serial),
                                            items = state.serials,
                                            onItemClick = { navigator.push(MediaDetailScreen(it)) },
                                            onSeeAllClick = { navigator.push(MediaListScreen(MediaType.SERIAL)) }
                                        )
                                    }
                                    if (state.anime.isNotEmpty()) {
                                        MediaSection(
                                            title = stringResource(Res.string.home_anime),
                                            items = state.anime,
                                            onItemClick = { navigator.push(MediaDetailScreen(it)) },
                                            onSeeAllClick = { navigator.push(MediaListScreen(MediaType.ANIME)) }
                                        )
                                    }
                                }
                            }
                        }

                        1 -> {
                            searchScreen.Content()
                        }
                        2 -> {
                            discoverScreen.RenderContent(isActiveTab = pagerState.currentPage == 2)
                        }
                        3 -> {
                            libraryScreen.Content()
                        }
                        4 -> {
                            profileScreen.Content()
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun HomeTopBar(
    hasBadge: Boolean = false,
    onMailClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "OM",
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.ExtraBold,
                fontSize = 18.sp
            )
        }

        Spacer(modifier = Modifier.width(16.dp))

        Text(
            text = "Omni",
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 32.sp,
            letterSpacing = 0.5.sp
        )

        Spacer(modifier = Modifier.weight(1f))

        val iconBgColor = if (isSystemInDarkTheme()) Color(0xFF2A2A2A) else Color(0xFFF0F0F0)

        Box(
            modifier = Modifier
                .size(48.dp)
                .background(iconBgColor, CircleShape)
                .clip(CircleShape)
                .clickable { onMailClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Email,
                contentDescription = stringResource(Res.string.common_inbox),
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(26.dp)
            )
            if (hasBadge) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 10.dp, end = 10.dp)
                        .size(10.dp)
                        .background(Color(0xFFE53935), CircleShape)
                )
            }
        }
    }
}

@Composable
fun MediaSection(title: String, items: List<MediaPreview>, onItemClick: (MediaPreview) -> Unit, onSeeAllClick: () -> Unit) {
    Column(modifier = Modifier.padding(bottom = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = stringResource(Res.string.see_all),
                color = MaterialTheme.colorScheme.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .clickable { onSeeAllClick() }
                    .padding(4.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            items(items, key = { it.canonicalKey }) { item ->
                MediaCardItem(item = item, onClick = { onItemClick(item) })
            }
        }
    }
}

@Composable
fun MediaCardItem(item: MediaPreview, onClick: () -> Unit) {
    val placeholderColor = if (isSystemInDarkTheme()) Color(0xFF2A2A2A) else Color(0xFFE0E0E0)

    Column(
        modifier = Modifier
            .width(140.dp)
            .clickable { onClick() }
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(16.dp))
                .background(placeholderColor)
        ) {
            AsyncImage(
                model = item.posterUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = rememberVectorPainter(Icons.Default.Warning)
            )

            MediaPosterRatingBadges(item = item, compact = false)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = item.title,
            color = MaterialTheme.colorScheme.onBackground,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
