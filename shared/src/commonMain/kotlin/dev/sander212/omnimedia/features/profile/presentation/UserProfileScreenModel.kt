package dev.sander212.omnimedia.features.profile.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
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
import dev.sander212.omnimedia.features.user.domain.usecase.GetUserProfileUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.*

class UserProfileScreenModel(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val getUserReviewsUseCase: GetUserReviewsUseCase,
    private val toggleReviewLikeUseCase: ToggleReviewLikeUseCase,
    private val observeFriendsUseCase: ObserveFriendsUseCase,
    private val getFriendshipStatusUseCase: GetFriendshipStatusUseCase,
    private val sendFriendRequestUseCase: SendFriendRequestUseCase,
    private val acceptFriendRequestUseCase: AcceptFriendRequestUseCase,
    private val removeFriendUseCase: RemoveFriendUseCase
) : StateScreenModel<UserProfileState>(UserProfileState()) {

    private var libraryStatsJob: Job? = null
    private var friendsJob: Job? = null
    private var observingLibraryUid: String? = null
    private var observingFriendsUid: String? = null

    private val allGenreOptions = listOf(
        ProfileGenreOption(28, Res.string.genre_action),
        ProfileGenreOption(12, Res.string.genre_adventure),
        ProfileGenreOption(16, Res.string.genre_animation),
        ProfileGenreOption(35, Res.string.genre_comedy),
        ProfileGenreOption(80, Res.string.genre_crime),
        ProfileGenreOption(99, Res.string.genre_documentary),
        ProfileGenreOption(18, Res.string.genre_drama),
        ProfileGenreOption(10751, Res.string.genre_family),
        ProfileGenreOption(14, Res.string.genre_fantasy),
        ProfileGenreOption(36, Res.string.genre_history),
        ProfileGenreOption(27, Res.string.genre_horror),
        ProfileGenreOption(10402, Res.string.genre_music),
        ProfileGenreOption(9648, Res.string.genre_mystery),
        ProfileGenreOption(10749, Res.string.genre_romance),
        ProfileGenreOption(878, Res.string.genre_scifi),
        ProfileGenreOption(53, Res.string.genre_thriller),
        ProfileGenreOption(10752, Res.string.genre_war),
        ProfileGenreOption(37, Res.string.genre_western),
        ProfileGenreOption(10762, Res.string.genre_kids)
    )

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
                mutableState.update { it.copy(friendshipStatus = FriendshipStatus.REQUEST_SENT) }
                screenModelScope.launch {
                    sendFriendRequestUseCase(targetUid)
                }
            }
            UserProfileEvent.OnAcceptFriendRequest -> {
                val targetUid = state.value.userId
                if (targetUid.isBlank()) return
                val notifId = state.value.incomingNotificationId ?: "friend_req_$targetUid"
                mutableState.update { it.copy(friendshipStatus = FriendshipStatus.FRIEND) }
                screenModelScope.launch {
                    acceptFriendRequestUseCase(notifId, targetUid)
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
                        removeFriendUseCase(targetUid)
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
        val fallbackName = initialUsername.ifBlank { "User" }
        val fallbackAvatar = initialAvatarUrl?.takeIf { it.isNotBlank() }
            ?: "https://ui-avatars.com/api/?name=$fallbackName&background=5A75B3&color=fff&size=256"

        val shouldShowLoading = mutableState.value.userId != userId || mutableState.value.username.isBlank()

        mutableState.update {
            it.copy(
                isLoading = shouldShowLoading,
                userId = userId,
                username = it.username.ifBlank { fallbackName },
                avatarUrl = it.avatarUrl.ifBlank { fallbackAvatar },
                availableGenres = allGenreOptions
            )
        }

        observeUserLibraryStats(userId)
        observeUserFriends(userId)

        screenModelScope.launch {
            val validGenreIds = allGenreOptions.map { it.id }.toSet()

            val profileDeferred = async { getUserProfileUseCase(userId) }
            val friendshipStatusDeferred = async { getFriendshipStatusUseCase(userId) }
            val reviewsDeferred = async { getUserReviewsUseCase(userId) }

            val profileResult = profileDeferred.await()
            val friendshipStatusResult = friendshipStatusDeferred.await()
            val reviewsResult = reviewsDeferred.await()

            val profile = profileResult.getOrNull()
            val resolvedName = profile?.username?.ifBlank { fallbackName } ?: fallbackName
            val resolvedAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
                ?: initialAvatarUrl?.takeIf { it.isNotBlank() }
                ?: "https://ui-avatars.com/api/?name=$resolvedName&background=5A75B3&color=fff&size=256"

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
                    isOwnReview = rev.isOwnReview
                )
            }

            mutableState.update { state ->
                state.copy(
                    isLoading = false,
                    username = resolvedName,
                    bio = profile?.bio ?: state.bio,
                    avatarUrl = resolvedAvatar,
                    favoriteGenreIds = profile?.favoriteGenres?.filter { it in validGenreIds }?.take(5)
                        ?: state.favoriteGenreIds,
                    friendshipStatus = resolvedFriendshipStatus,
                    incomingNotificationId = notifId,
                    reviews = reviewItems ?: state.reviews
                )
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
                    if (rev.mediaId == target.mediaId && rev.mediaType == target.mediaType) {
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
                reviewAuthorId = authorId
            ).onSuccess { updated ->
                mutableState.update { state ->
                    state.copy(
                        reviews = state.reviews.map { rev ->
                            if (rev.mediaId == updated.mediaId && rev.mediaType == updated.mediaType) {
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
