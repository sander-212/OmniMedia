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
    val isEmailPasswordUser: Boolean = false,
    val isLoggedOut: Boolean = false,

    val stats: UserStats = UserStats(0, 0, 0, 0),
    val favoriteGenreIds: List<Int> = emptyList(),
    val availableGenres: List<ProfileGenreOption> = emptyList(),

    val isEditingProfile: Boolean = false,
    val editUsername: String = "",
    val editBio: String = "",
    val editFavoriteGenreIds: List<Int> = emptyList(),
    val selectedAvatarBytes: ByteArray? = null,
    val isSavingChanges: Boolean = false,

    val isChangingPassword: Boolean = false,
    val currentPassword: String = "",
    val newPassword: String = "",
    val confirmNewPassword: String = "",
    val isSavingPassword: Boolean = false,
    val passwordError: String? = null,
    val isPasswordChangedSuccess: Boolean = false,

    val isDeleteAccountDialogVisible: Boolean = false,
    val deleteAccountPassword: String = "",
    val isDeletingAccount: Boolean = false,
    val deleteAccountError: String? = null,

    val friends: List<FriendUser> = emptyList(),
    val friendsAvatars: List<String> = emptyList(),
    val reviews: List<ReviewPreview> = emptyList(),
    val reviewToDelete: ReviewPreview? = null
)

sealed interface ProfileEvent {
    data object OnEditProfileClicked : ProfileEvent
    data object OnShareClicked : ProfileEvent

    data object OnDismissEditDialog : ProfileEvent
    data class OnUsernameChanged(val name: String) : ProfileEvent
    data class OnBioChanged(val bio: String) : ProfileEvent
    data class OnToggleFavoriteGenre(val genreId: Int) : ProfileEvent
    data class OnAvatarSelected(val bytes: ByteArray) : ProfileEvent
    data object OnSaveChangesClicked : ProfileEvent

    data object OnChangePasswordClicked : ProfileEvent
    data object OnDismissPasswordDialog : ProfileEvent
    data class OnCurrentPasswordChanged(val password: String) : ProfileEvent
    data class OnNewPasswordChanged(val password: String) : ProfileEvent
    data class OnConfirmNewPasswordChanged(val password: String) : ProfileEvent
    data object OnSubmitChangePasswordClicked : ProfileEvent
    data object OnDismissPasswordSuccess : ProfileEvent

    data class OnRequestDeleteReview(val review: ReviewPreview) : ProfileEvent
    data object OnConfirmDeleteReview : ProfileEvent
    data object OnDismissDeleteReviewDialog : ProfileEvent

    data object OnSignOutClicked : ProfileEvent

    data object OnDeleteAccountClicked : ProfileEvent
    data object OnDismissDeleteAccountDialog : ProfileEvent
    data class OnDeleteAccountPasswordChanged(val password: String) : ProfileEvent
    data object OnConfirmDeleteAccountWithPassword : ProfileEvent
    data class OnConfirmDeleteAccountWithGoogle(val idToken: String, val accessToken: String?) : ProfileEvent
    data class OnDeleteAccountReauthError(val message: String) : ProfileEvent
}
