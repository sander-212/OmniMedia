package dev.sander212.omnimedia.features.profile.presentation

import androidx.compose.runtime.Immutable

data class UserStats(
    val movies: Int = 0,
    val series: Int = 0,
    val anime: Int = 0,
    val totalWatched: Int = 0
)
data class ReviewPreview(val title: String, val yearType: String, val rating: Int, val text: String, val timeAgo: String, val likes: Int)

@Immutable
data class ProfileState(
    val isLoading: Boolean = true,
    val username: String = "",
    val avatarUrl: String = "",
    val bio: String = "",

    val stats: UserStats = UserStats(20, 20, 20, 32),
    val genres: List<String> = listOf("Sci-Fi", "Thriller", "Cyberpunk"),

    val isEditingProfile: Boolean = false,
    val editUsername: String = "",
    val editBio: String = "",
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
    data class OnAvatarSelected(val bytes: ByteArray) : ProfileEvent
    data object OnSaveChangesClicked : ProfileEvent
}