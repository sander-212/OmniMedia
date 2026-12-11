package dev.sander212.omnimedia.features.profile.presentation

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import org.jetbrains.compose.resources.StringResource

data class UserStats(
    val movies: Int = 0,
    val series: Int = 0,
    val anime: Int = 0,
    val totalWatched: Int = 0
)

data class ReviewPreview(
    val mediaId: Int,
    val mediaType: MediaType,
    val title: String,
    val releaseYear: String,
    val posterUrl: String,
    val yearType: String,
    val rating: Int,
    val text: String,
    val containsSpoilers: Boolean,
    val timeAgo: String,
    val likes: Int,
    val isMovie: Boolean = (mediaType == MediaType.MOVIE)
)

data class ProfileGenreOption(
    val id: Int,
    val nameRes: StringResource
)

@Immutable
data class ProfileState(
    val isLoading: Boolean = true,
    val username: String = "",
    val avatarUrl: String = "",
    val bio: String = "",

    val stats: UserStats = UserStats(0, 0, 0, 0),
    val favoriteGenreIds: List<Int> = emptyList(),
    val availableGenres: List<ProfileGenreOption> = ProfileGenreOptions.ALL,

    val friends: List<FriendUser> = emptyList(),
    val friendsAvatars: List<String> = emptyList(),
    val reviews: List<ReviewPreview> = emptyList(),
    val reviewToDelete: ReviewPreview? = null
)

sealed interface ProfileEvent {
    data object OnShareClicked : ProfileEvent
    data class OnRequestDeleteReview(val review: ReviewPreview) : ProfileEvent
    data object OnConfirmDeleteReview : ProfileEvent
    data object OnDismissDeleteReviewDialog : ProfileEvent
}
