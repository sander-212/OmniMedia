package dev.sander212.omnimedia.features.profile.presentation

import androidx.compose.runtime.Immutable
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
    val isOwnReview: Boolean
)

@Immutable
data class UserProfileState(
    val isLoading: Boolean = true,
    val userId: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val stats: UserStats = UserStats(0, 0, 0, 0),
    val favoriteGenreIds: List<Int> = emptyList(),
    val availableGenres: List<ProfileGenreOption> = emptyList(),
    val friendsAvatars: List<String> = emptyList(),
    val reviews: List<UserProfileReviewItem> = emptyList()
)

sealed interface UserProfileEvent {
    data class OnInit(
        val userId: String,
        val initialUsername: String,
        val initialAvatarUrl: String?
    ) : UserProfileEvent

    data class OnToggleReviewLike(val review: UserProfileReviewItem) : UserProfileEvent
}
