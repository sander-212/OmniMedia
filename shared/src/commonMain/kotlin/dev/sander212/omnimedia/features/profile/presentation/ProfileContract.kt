package dev.sander212.omnimedia.features.profile.presentation

import androidx.compose.runtime.Immutable
import org.jetbrains.compose.resources.StringResource

data class UserStats(
    val movies: Int = 0,
    val series: Int = 0,
    val anime: Int = 0,
    val totalWatched: Int = 0
)

data class ReviewPreview(
    val title: String,
    val yearType: String,
    val rating: Int,
    val text: String,
    val timeAgo: String,
    val likes: Int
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
    val availableGenres: List<ProfileGenreOption> = emptyList(),

    val isEditingProfile: Boolean = false,
    val editUsername: String = "",
    val editBio: String = "",
    val editFavoriteGenreIds: List<Int> = emptyList(),
    val selectedAvatarBytes: ByteArray? = null,
    val isSavingChanges: Boolean = false,

    val friendsAvatars: List<String> = emptyList(),
    val reviews: List<ReviewPreview> = emptyList()
)

sealed interface ProfileEvent {
    data object OnEditProfileClicked : ProfileEvent
    data object OnSettingsClicked : ProfileEvent
    data object OnShareClicked : ProfileEvent

    data object OnDismissEditDialog : ProfileEvent
    data class OnUsernameChanged(val name: String) : ProfileEvent
    data class OnBioChanged(val bio: String) : ProfileEvent
    data class OnToggleFavoriteGenre(val genreId: Int) : ProfileEvent
    data class OnAvatarSelected(val bytes: ByteArray) : ProfileEvent
    data object OnSaveChangesClicked : ProfileEvent
}
