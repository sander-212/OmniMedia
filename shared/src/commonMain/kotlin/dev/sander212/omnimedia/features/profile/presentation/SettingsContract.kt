package dev.sander212.omnimedia.features.profile.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import dev.sander212.omnimedia.core.utils.AvatarCropParams
import dev.sander212.omnimedia.core.utils.DecodedAvatarPreview

@Immutable
data class SettingsState(
    val username: String = "",
    val avatarUrl: String = "",
    val bio: String = "",
    val favoriteGenreIds: List<Int> = emptyList(),
    val availableGenres: List<ProfileGenreOption> = ProfileGenreOptions.ALL,
    val isEmailPasswordUser: Boolean = false,
    val isLoggedOut: Boolean = false,

    val isEditingProfile: Boolean = false,
    val editUsername: String = "",
    val editBio: String = "",
    val editFavoriteGenreIds: List<Int> = emptyList(),
    val croppedAvatarPreview: ImageBitmap? = null,
    val hasPendingAvatarChange: Boolean = false,
    val canCenterAvatar: Boolean = false,
    val isProcessingAvatar: Boolean = false,
    val isSavingChanges: Boolean = false,
    val editProfileError: String? = null,

    val isAvatarCropperVisible: Boolean = false,
    val cropperPreview: DecodedAvatarPreview? = null,
    val cropperInitialParams: AvatarCropParams = AvatarCropParams.CENTERED,
    val isApplyingCrop: Boolean = false,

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
    val deleteAccountError: String? = null
)

sealed interface SettingsEvent {
    data object OnEditProfileClicked : SettingsEvent
    data object OnDismissEditDialog : SettingsEvent
    data class OnUsernameChanged(val name: String) : SettingsEvent
    data class OnBioChanged(val bio: String) : SettingsEvent
    data class OnToggleFavoriteGenre(val genreId: Int) : SettingsEvent
    data class OnRawAvatarPicked(val bytes: ByteArray) : SettingsEvent
    data class OnAvatarPickError(val message: String) : SettingsEvent
    data object OnCenterAvatarClicked : SettingsEvent
    data class OnConfirmAvatarCrop(val params: AvatarCropParams) : SettingsEvent
    data object OnDismissAvatarCropper : SettingsEvent
    data object OnSaveChangesClicked : SettingsEvent

    data object OnChangePasswordClicked : SettingsEvent
    data object OnDismissPasswordDialog : SettingsEvent
    data class OnCurrentPasswordChanged(val password: String) : SettingsEvent
    data class OnNewPasswordChanged(val password: String) : SettingsEvent
    data class OnConfirmNewPasswordChanged(val password: String) : SettingsEvent
    data object OnSubmitChangePasswordClicked : SettingsEvent
    data object OnDismissPasswordSuccess : SettingsEvent

    data object OnSignOutClicked : SettingsEvent

    data object OnDeleteAccountClicked : SettingsEvent
    data object OnDismissDeleteAccountDialog : SettingsEvent
    data class OnDeleteAccountPasswordChanged(val password: String) : SettingsEvent
    data object OnConfirmDeleteAccountWithPassword : SettingsEvent
    data class OnConfirmDeleteAccountWithGoogle(val idToken: String, val accessToken: String?) : SettingsEvent
    data class OnDeleteAccountReauthError(val message: String) : SettingsEvent
}
