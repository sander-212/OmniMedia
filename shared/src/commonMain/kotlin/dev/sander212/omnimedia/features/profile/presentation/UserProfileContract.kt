package dev.sander212.omnimedia.features.profile.presentation

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.media.domain.model.MediaType

@Immutable
data class UserProfileReviewItem(
    val mediaId: Int,
    val mediaType: MediaType,
    val title: String,
    val releaseYear: String,
    val posterUrl: String,
    val yearType: String,
    val rating: Int,
    val text: String,
    val containsSpoilers: Boolean,
    val likes: Int,
    val isLikedByCurrentUser: Boolean,
    val isOwnReview: Boolean,
    val isMovie: Boolean = (mediaType == MediaType.MOVIE)
)

@Immutable
data class UserProfileState(
    val isLoading: Boolean = true,
    val isNotFound: Boolean = false,
    val userId: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val stats: UserStats = UserStats(0, 0, 0, 0),
    val favoriteGenreIds: List<Int> = emptyList(),
    val availableGenres: List<ProfileGenreOption> = emptyList(),
    val friends: List<FriendUser> = emptyList(),
    val friendsAvatars: List<String> = emptyList(),
    val reviews: List<UserProfileReviewItem> = emptyList(),
    val friendshipStatus: FriendshipStatus = FriendshipStatus.NONE,
    val incomingNotificationId: String? = null,
    val showRemoveFriendDialog: Boolean = false
)

sealed interface UserProfileEvent {
    data class OnInit(
        val userId: String,
        val initialUsername: String,
        val initialAvatarUrl: String?
    ) : UserProfileEvent

    data class OnToggleReviewLike(val review: UserProfileReviewItem) : UserProfileEvent
    data object OnSendFriendRequest : UserProfileEvent
    data object OnAcceptFriendRequest : UserProfileEvent
    data object OnRequestRemoveFriend : UserProfileEvent
    data object OnConfirmRemoveFriend : UserProfileEvent
    data object OnDismissRemoveFriendDialog : UserProfileEvent
}
