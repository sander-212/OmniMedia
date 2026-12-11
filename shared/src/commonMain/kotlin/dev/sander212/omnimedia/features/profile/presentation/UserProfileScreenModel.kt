package dev.sander212.omnimedia.features.profile.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.core.utils.AvatarUrlUtils
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.friends.domain.usecase.AcceptFriendRequestUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.GetFriendshipStatusUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveFriendsUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.RemoveFriendUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SendFriendRequestUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.usecase.GetUserReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.ToggleReviewLikeUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.GetCachedUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.ObserveUserProfileUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class UserProfileScreenModel(
    private val observeUserProfileUseCase: ObserveUserProfileUseCase,
    private val getCachedUserProfileUseCase: GetCachedUserProfileUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val getUserReviewsUseCase: GetUserReviewsUseCase,
    private val toggleReviewLikeUseCase: ToggleReviewLikeUseCase,
    private val observeFriendsUseCase: ObserveFriendsUseCase,
    private val getFriendshipStatusUseCase: GetFriendshipStatusUseCase,
    private val sendFriendRequestUseCase: SendFriendRequestUseCase,
    private val acceptFriendRequestUseCase: AcceptFriendRequestUseCase,
    private val removeFriendUseCase: RemoveFriendUseCase
) : StateScreenModel<UserProfileState>(UserProfileState()) {

    private var profileJob: Job? = null
    private var libraryStatsJob: Job? = null
    private var friendsJob: Job? = null
    private var observingProfileUid: String? = null
    private var observingLibraryUid: String? = null
    private var observingFriendsUid: String? = null

    fun onEvent(event: UserProfileEvent) {
        when (event) {
            is UserProfileEvent.OnInit -> {
                loadProfile(
                    userId = event.userId,
                    initialUsername = event.initialUsername,
                    initialAvatarUrl = event.initialAvatarUrl
                )
            }
            is UserProfileEvent.OnToggleReviewLike -> {
                handleToggleLike(event.review)
            }
            UserProfileEvent.OnSendFriendRequest -> {
                val targetUid = state.value.userId
                if (targetUid.isBlank()) return
                val previousStatus = state.value.friendshipStatus
                mutableState.update { it.copy(friendshipStatus = FriendshipStatus.REQUEST_SENT) }
                screenModelScope.launch {
                    sendFriendRequestUseCase(targetUid).onFailure {
                        mutableState.update { it.copy(friendshipStatus = previousStatus) }
                    }
                }
            }
            UserProfileEvent.OnAcceptFriendRequest -> {
                val targetUid = state.value.userId
                if (targetUid.isBlank()) return
                val previousStatus = state.value.friendshipStatus
                val notifId = state.value.incomingNotificationId ?: "friend_req_$targetUid"
                mutableState.update { it.copy(friendshipStatus = FriendshipStatus.FRIEND) }
                screenModelScope.launch {
                    acceptFriendRequestUseCase(notifId, targetUid).onFailure {
                        mutableState.update { it.copy(friendshipStatus = previousStatus) }
                    }
                }
            }
            UserProfileEvent.OnRequestRemoveFriend -> {
                mutableState.update { it.copy(showRemoveFriendDialog = true) }
            }
            UserProfileEvent.OnDismissRemoveFriendDialog -> {
                mutableState.update { it.copy(showRemoveFriendDialog = false) }
            }
            UserProfileEvent.OnConfirmRemoveFriend -> {
                val targetUid = state.value.userId
                val currentUid = Firebase.auth.currentUser?.uid
                val previousStatus = state.value.friendshipStatus
                val previousFriends = state.value.friends
                mutableState.update { state ->
                    val updatedFriends = if (currentUid != null) {
                        state.friends.filterNot { it.uid == currentUid }
                    } else state.friends
                    state.copy(
                        showRemoveFriendDialog = false,
                        friendshipStatus = FriendshipStatus.NONE,
                        friends = updatedFriends,
                        friendsAvatars = updatedFriends.map { it.avatarUrl }
                    )
                }
                if (targetUid.isNotBlank()) {
                    screenModelScope.launch {
                        removeFriendUseCase(targetUid).onFailure {
                            mutableState.update { state ->
                                state.copy(
                                    friendshipStatus = previousStatus,
                                    friends = previousFriends,
                                    friendsAvatars = previousFriends.map { it.avatarUrl }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    private fun loadProfile(
        userId: String,
        initialUsername: String,
        initialAvatarUrl: String?
    ) {
        val cachedProfile = getCachedUserProfileUseCase(userId)
        val fallbackName = cachedProfile?.username?.takeIf { it.isNotBlank() }
            ?: initialUsername.ifBlank { "User" }
        val fallbackAvatar = cachedProfile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: initialAvatarUrl?.takeIf { it.isNotBlank() }
            ?: AvatarUrlUtils.buildFallbackAvatarUrl(fallbackName)

        val hasWarmProfile = cachedProfile != null ||
            (mutableState.value.userId == userId && mutableState.value.username.isNotBlank())

        val cachedStats = cachedProfile?.moviesCount?.let { movies ->
            val series = cachedProfile.seriesCount ?: 0
            val anime = cachedProfile.animeCount ?: 0
            UserStats(
                movies = movies,
                series = series,
                anime = anime,
                totalWatched = movies + series + anime
            )
        }

        mutableState.update { state ->
            state.copy(
                isLoading = !hasWarmProfile,
                isNotFound = false,
                userId = userId,
                username = cachedProfile?.username?.ifBlank { fallbackName }
                    ?: state.username.ifBlank { fallbackName },
                bio = cachedProfile?.bio?.orEmpty() ?: if (state.userId == userId) state.bio else "",
                avatarUrl = fallbackAvatar,
                favoriteGenreIds = cachedProfile?.favoriteGenres
                    ?.filter { it in ProfileGenreOptions.VALID_IDS }
                    ?.distinct()
                    ?.take(5)
                    ?: if (state.userId == userId) state.favoriteGenreIds else emptyList(),
                stats = cachedStats ?: if (state.userId == userId) state.stats else UserStats(),
                availableGenres = ProfileGenreOptions.ALL
            )
        }

        observeUserProfile(userId, fallbackName, initialAvatarUrl)
        observeUserFriends(userId)

        screenModelScope.launch {
            val friendshipStatusDeferred = async { getFriendshipStatusUseCase(userId) }
            val reviewsDeferred = async { getUserReviewsUseCase(userId) }

            val friendshipStatusResult = friendshipStatusDeferred.await()
            val reviewsResult = reviewsDeferred.await()

            val currentUid = Firebase.auth.currentUser?.uid
            val isFriendFromState = currentUid != null && mutableState.value.friends.any { it.uid == currentUid }
            val (statusFromUseCase, notifId) = friendshipStatusResult.getOrNull()
                ?: ((if (isFriendFromState) FriendshipStatus.FRIEND else FriendshipStatus.NONE) to null)
            val resolvedFriendshipStatus = if (isFriendFromState && statusFromUseCase == FriendshipStatus.NONE) {
                FriendshipStatus.FRIEND
            } else {
                statusFromUseCase
            }

            val reviewItems = reviewsResult.getOrNull()?.map { rev ->
                val typeLabel = when (rev.mediaType) {
                    MediaType.MOVIE -> "Movie"
                    MediaType.SERIAL -> "Series"
                    MediaType.ANIME -> "Anime"
                }
                val yearPart = if (rev.mediaYear.isNotBlank()) "${rev.mediaYear} • $typeLabel" else typeLabel
                UserProfileReviewItem(
                    mediaId = rev.mediaId,
                    mediaType = rev.mediaType,
                    title = rev.mediaTitle,
                    releaseYear = rev.mediaYear,
                    posterUrl = rev.posterUrl,
                    yearType = yearPart,
                    rating = rev.rating,
                    text = rev.text,
                    containsSpoilers = rev.containsSpoilers,
                    likes = rev.likesCount,
                    isLikedByCurrentUser = rev.isLikedByCurrentUser,
                    isOwnReview = rev.isOwnReview,
                    isMovie = rev.isMovie
                )
            }

            mutableState.update { state ->
                state.copy(
                    isLoading = false,
                    friendshipStatus = resolvedFriendshipStatus,
                    incomingNotificationId = notifId,
                    reviews = reviewItems ?: state.reviews
                )
            }
        }
    }

    private fun observeUserProfile(
        userId: String,
        fallbackName: String,
        initialAvatarUrl: String?
    ) {
        if (observingProfileUid == userId && profileJob?.isActive == true) return
        observingProfileUid = userId
        profileJob?.cancel()
        profileJob = screenModelScope.launch {
            observeUserProfileUseCase(userId)
                .catch {
                    mutableState.update { it.copy(isLoading = false) }
                }
                .collectLatest { profile ->
                    if (profile != null) {
                        val resolvedName = profile.username.ifBlank { fallbackName }
                        val resolvedAvatar = profile.avatarUrl?.takeIf { it.isNotBlank() }
                            ?: initialAvatarUrl?.takeIf { it.isNotBlank() }
                            ?: AvatarUrlUtils.buildFallbackAvatarUrl(resolvedName)
                        val denormalizedStats = profile.moviesCount?.let { movies ->
                            val series = profile.seriesCount ?: 0
                            val anime = profile.animeCount ?: 0
                            UserStats(
                                movies = movies,
                                series = series,
                                anime = anime,
                                totalWatched = movies + series + anime
                            )
                        }
                        if (denormalizedStats != null) {
                            libraryStatsJob?.cancel()
                            libraryStatsJob = null
                            observingLibraryUid = null
                        } else {
                            observeUserLibraryStats(userId)
                        }
                        mutableState.update { state ->
                            state.copy(
                                isLoading = false,
                                isNotFound = false,
                                username = resolvedName,
                                bio = profile.bio.orEmpty(),
                                avatarUrl = resolvedAvatar,
                                stats = denormalizedStats ?: state.stats,
                                favoriteGenreIds = profile.favoriteGenres
                                    .filter { it in ProfileGenreOptions.VALID_IDS }
                                    .distinct()
                                    .take(5)
                            )
                        }
                    } else {
                        mutableState.update {
                            it.copy(
                                isLoading = false,
                                isNotFound = true
                            )
                        }
                    }
                }
        }
    }

    private fun observeUserFriends(userId: String) {
        if (observingFriendsUid == userId && friendsJob?.isActive == true) return
        observingFriendsUid = userId
        friendsJob?.cancel()
        friendsJob = screenModelScope.launch {
            observeFriendsUseCase(userId)
                .catch { /* Ignore */ }
                .collectLatest { friends ->
                    val currentUid = Firebase.auth.currentUser?.uid
                    val isFriendInList = currentUid != null && friends.any { it.uid == currentUid }
                    mutableState.update { state ->
                        val nextStatus = if (isFriendInList && state.friendshipStatus == FriendshipStatus.NONE) {
                            FriendshipStatus.FRIEND
                        } else {
                            state.friendshipStatus
                        }
                        state.copy(
                            friends = friends,
                            friendsAvatars = friends.map { it.avatarUrl },
                            friendshipStatus = nextStatus
                        )
                    }
                }
        }
    }

    private fun observeUserLibraryStats(userId: String) {
        if (observingLibraryUid == userId && libraryStatsJob?.isActive == true) return
        observingLibraryUid = userId
        libraryStatsJob?.cancel()
        libraryStatsJob = screenModelScope.launch {
            getLibraryItemsUseCase(userId)
                .catch { /* Ignore permission errors */ }
                .collectLatest { items ->
                    val countedItems = items.filter {
                        it.listType == LibraryListType.WATCHED || it.listType == LibraryListType.FAVORITES
                    }
                    val moviesCount = countedItems.count { it.mediaType == MediaType.MOVIE.name }
                    val seriesCount = countedItems.count { it.mediaType == MediaType.SERIAL.name }
                    val animeCount = countedItems.count { it.mediaType == MediaType.ANIME.name }
                    val totalWatchedCount = countedItems.size

                    mutableState.update { state ->
                        state.copy(
                            stats = UserStats(
                                movies = moviesCount,
                                series = seriesCount,
                                anime = animeCount,
                                totalWatched = totalWatchedCount
                            )
                        )
                    }
                }
        }
    }

    private fun handleToggleLike(target: UserProfileReviewItem) {
        if (target.isOwnReview) return
        val authorId = mutableState.value.userId
        if (authorId.isBlank()) return

        val optimisticLiked = !target.isLikedByCurrentUser
        val optimisticCount = if (optimisticLiked) {
            target.likes + 1
        } else {
            (target.likes - 1).coerceAtLeast(0)
        }

        mutableState.update { state ->
            state.copy(
                reviews = state.reviews.map { rev ->
                    if (rev.mediaId == target.mediaId && rev.mediaType == target.mediaType && rev.isMovie == target.isMovie) {
                        rev.copy(
                            isLikedByCurrentUser = optimisticLiked,
                            likes = optimisticCount
                        )
                    } else rev
                }
            )
        }

        screenModelScope.launch {
            toggleReviewLikeUseCase(
                mediaId = target.mediaId,
                mediaType = target.mediaType,
                reviewAuthorId = authorId,
                isMovie = target.isMovie
            ).onSuccess { updated ->
                mutableState.update { state ->
                    state.copy(
                        reviews = state.reviews.map { rev ->
                            if (rev.mediaId == updated.mediaId && rev.mediaType == updated.mediaType && rev.isMovie == updated.isMovie) {
                                rev.copy(
                                    isLikedByCurrentUser = updated.isLikedByCurrentUser,
                                    likes = updated.likesCount
                                )
                            } else rev
                        }
                    )
                }
            }
        }
    }
}
