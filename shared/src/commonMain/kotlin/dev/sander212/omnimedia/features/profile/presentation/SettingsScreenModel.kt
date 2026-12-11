package dev.sander212.omnimedia.features.profile.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.core.utils.AvatarCropParams
import dev.sander212.omnimedia.core.utils.AvatarUrlUtils
import dev.sander212.omnimedia.core.utils.cropAndCompressAvatar
import dev.sander212.omnimedia.core.utils.decodeAvatarPreview
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.auth.domain.usecase.ChangePasswordUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.DeleteAccountUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.usecase.FetchAvatarBytesUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.GetCachedUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.ObserveUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UpdateUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UploadAvatarUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SettingsScreenModel(
    private val observeUserProfileUseCase: ObserveUserProfileUseCase,
    private val getCachedUserProfileUseCase: GetCachedUserProfileUseCase,
    private val updateUserProfileUseCase: UpdateUserProfileUseCase,
    private val uploadAvatarUseCase: UploadAvatarUseCase,
    private val fetchAvatarBytesUseCase: FetchAvatarBytesUseCase,
    private val authRepository: AuthRepository,
    private val signOutUseCase: SignOutUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase
) : StateScreenModel<SettingsState>(SettingsState()) {

    private var profileJob: Job? = null
    private var avatarProcessingJob: Job? = null
    private var isSigningOut: Boolean = false

    private var pendingCropSourceBytes: ByteArray? = null
    private var confirmedRawAvatarBytes: ByteArray? = null
    private var confirmedCropParams: AvatarCropParams = AvatarCropParams.CENTERED
    private var croppedAvatarBytes: ByteArray? = null
    private var rawProfileAvatarUrl: String? = null
    private var hasUserEditedDraft: Boolean = false

    init {
        val isEmailUser = authRepository.isEmailPasswordUser()
        mutableState.update { it.copy(isEmailPasswordUser = isEmailUser) }

        val currentUid = Firebase.auth.currentUser?.uid
        if (currentUid != null) {
            getCachedUserProfileUseCase(currentUid)?.let { applyProfile(it) }
            observeOwnProfile(currentUid)
        }
    }

    private fun observeOwnProfile(uid: String) {
        profileJob?.cancel()
        profileJob = screenModelScope.launch {
            observeUserProfileUseCase(uid)
                .catch { /* Ignore transient errors while observing */ }
                .collectLatest { profile ->
                    if (profile != null) {
                        applyProfile(profile)
                    }
                }
        }
    }

    private fun applyProfile(profile: UserProfile) {
        rawProfileAvatarUrl = profile.avatarUrl?.takeIf { it.isNotBlank() }
        val resolvedAvatarUrl = rawProfileAvatarUrl
            ?: AvatarUrlUtils.buildFallbackAvatarUrl(profile.username)
        val sanitizedGenres = profile.favoriteGenres
            .filter { it in ProfileGenreOptions.VALID_IDS }
            .distinct()
            .take(5)

        mutableState.update { state ->
            val shouldHydrateOpenDraft = state.isEditingProfile && !hasUserEditedDraft && !state.isSavingChanges
            state.copy(
                username = profile.username,
                bio = profile.bio.orEmpty(),
                avatarUrl = resolvedAvatarUrl,
                favoriteGenreIds = sanitizedGenres,
                canCenterAvatar = confirmedRawAvatarBytes != null || !AvatarUrlUtils.isFallbackAvatarUrl(rawProfileAvatarUrl),
                editUsername = if (shouldHydrateOpenDraft) profile.username else state.editUsername,
                editBio = if (shouldHydrateOpenDraft) profile.bio.orEmpty() else state.editBio,
                editFavoriteGenreIds = if (shouldHydrateOpenDraft) sanitizedGenres else state.editFavoriteGenreIds
            )
        }
    }

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.OnEditProfileClicked -> {
                clearAvatarDrafts()
                hasUserEditedDraft = false
                mutableState.update { state ->
                    state.copy(
                        isEditingProfile = true,
                        editUsername = state.username,
                        editBio = state.bio,
                        editFavoriteGenreIds = state.favoriteGenreIds,
                        croppedAvatarPreview = null,
                        hasPendingAvatarChange = false,
                        canCenterAvatar = !AvatarUrlUtils.isFallbackAvatarUrl(rawProfileAvatarUrl),
                        isProcessingAvatar = false,
                        isSavingChanges = false,
                        editProfileError = null,
                        isAvatarCropperVisible = false,
                        cropperPreview = null,
                        cropperInitialParams = AvatarCropParams.CENTERED,
                        isApplyingCrop = false
                    )
                }
            }

            is SettingsEvent.OnDismissEditDialog -> {
                if (mutableState.value.isSavingChanges) return
                avatarProcessingJob?.cancel()
                clearAvatarDrafts()
                hasUserEditedDraft = false
                mutableState.update {
                    it.copy(
                        isEditingProfile = false,
                        croppedAvatarPreview = null,
                        hasPendingAvatarChange = false,
                        isProcessingAvatar = false,
                        editProfileError = null,
                        isAvatarCropperVisible = false,
                        cropperPreview = null,
                        isApplyingCrop = false
                    )
                }
            }

            is SettingsEvent.OnUsernameChanged -> {
                hasUserEditedDraft = true
                mutableState.update { it.copy(editUsername = event.name, editProfileError = null) }
            }

            is SettingsEvent.OnBioChanged -> {
                hasUserEditedDraft = true
                mutableState.update { it.copy(editBio = event.bio, editProfileError = null) }
            }

            is SettingsEvent.OnToggleFavoriteGenre -> {
                hasUserEditedDraft = true
                mutableState.update { state ->
                    val current = state.editFavoriteGenreIds.toMutableList()
                    if (current.contains(event.genreId)) {
                        current.remove(event.genreId)
                    } else if (current.size < 5) {
                        current.add(event.genreId)
                    }
                    state.copy(editFavoriteGenreIds = current, editProfileError = null)
                }
            }

            is SettingsEvent.OnRawAvatarPicked -> {
                openCropperFromBytes(
                    bytes = event.bytes,
                    initialParams = AvatarCropParams.CENTERED
                )
            }

            is SettingsEvent.OnAvatarPickError -> {
                mutableState.update {
                    it.copy(
                        isProcessingAvatar = false,
                        editProfileError = event.message
                    )
                }
            }

            is SettingsEvent.OnCenterAvatarClicked -> {
                if (mutableState.value.isSavingChanges || mutableState.value.isProcessingAvatar) return
                val existingRaw = confirmedRawAvatarBytes
                if (existingRaw != null) {
                    openCropperFromBytes(
                        bytes = existingRaw,
                        initialParams = confirmedCropParams
                    )
                } else {
                    val remoteUrl = rawProfileAvatarUrl
                    if (remoteUrl.isNullOrBlank() || AvatarUrlUtils.isFallbackAvatarUrl(remoteUrl)) return
                    avatarProcessingJob?.cancel()
                    mutableState.update { it.copy(isProcessingAvatar = true, editProfileError = null) }
                    avatarProcessingJob = screenModelScope.launch {
                        val downloadResult = fetchAvatarBytesUseCase(remoteUrl)
                        downloadResult.fold(
                            onSuccess = { downloadedBytes ->
                                val preview = withContext(Dispatchers.Default) {
                                    decodeAvatarPreview(downloadedBytes, maxDimension = 1080)
                                }
                                if (preview != null) {
                                    pendingCropSourceBytes = downloadedBytes
                                    mutableState.update {
                                        it.copy(
                                            isProcessingAvatar = false,
                                            isAvatarCropperVisible = true,
                                            cropperPreview = preview,
                                            cropperInitialParams = AvatarCropParams.CENTERED,
                                            isApplyingCrop = false
                                        )
                                    }
                                } else {
                                    mutableState.update {
                                        it.copy(
                                            isProcessingAvatar = false,
                                            editProfileError = "Avatar decode failed"
                                        )
                                    }
                                }
                            },
                            onFailure = { err ->
                                mutableState.update {
                                    it.copy(
                                        isProcessingAvatar = false,
                                        editProfileError = err.message ?: "Network error"
                                    )
                                }
                            }
                        )
                    }
                }
            }

            is SettingsEvent.OnConfirmAvatarCrop -> {
                val sourceBytes = pendingCropSourceBytes ?: return
                if (mutableState.value.isApplyingCrop) return
                mutableState.update { it.copy(isApplyingCrop = true, editProfileError = null) }
                avatarProcessingJob?.cancel()
                avatarProcessingJob = screenModelScope.launch {
                    val processed = withContext(Dispatchers.Default) {
                        val jpegBytes = cropAndCompressAvatar(
                            sourceBytes = sourceBytes,
                            cropParams = event.params,
                            outputSizePx = 512,
                            jpegQuality = 88
                        ) ?: return@withContext null
                        val preview = decodeAvatarPreview(jpegBytes, maxDimension = 512)
                            ?: return@withContext null
                        jpegBytes to preview.bitmap
                    }

                    if (processed != null) {
                        val (jpegBytes, previewBitmap) = processed
                        confirmedRawAvatarBytes = sourceBytes
                        confirmedCropParams = event.params
                        croppedAvatarBytes = jpegBytes
                        pendingCropSourceBytes = null
                        hasUserEditedDraft = true

                        mutableState.update {
                            it.copy(
                                isApplyingCrop = false,
                                isAvatarCropperVisible = false,
                                cropperPreview = null,
                                croppedAvatarPreview = previewBitmap,
                                hasPendingAvatarChange = true,
                                canCenterAvatar = true,
                                editProfileError = null
                            )
                        }
                    } else {
                        mutableState.update {
                            it.copy(
                                isApplyingCrop = false,
                                editProfileError = "Avatar decode failed"
                            )
                        }
                    }
                }
            }

            is SettingsEvent.OnDismissAvatarCropper -> {
                if (mutableState.value.isApplyingCrop) return
                pendingCropSourceBytes = null
                mutableState.update {
                    it.copy(
                        isAvatarCropperVisible = false,
                        cropperPreview = null,
                        isApplyingCrop = false
                    )
                }
            }

            is SettingsEvent.OnSaveChangesClicked -> saveChanges()

            is SettingsEvent.OnChangePasswordClicked -> {
                mutableState.update {
                    it.copy(
                        isChangingPassword = true,
                        currentPassword = "",
                        newPassword = "",
                        confirmNewPassword = "",
                        passwordError = null
                    )
                }
            }

            is SettingsEvent.OnDismissPasswordDialog -> {
                if (mutableState.value.isSavingPassword) return
                mutableState.update {
                    it.copy(
                        isChangingPassword = false,
                        passwordError = null
                    )
                }
            }

            is SettingsEvent.OnCurrentPasswordChanged -> {
                mutableState.update { it.copy(currentPassword = event.password, passwordError = null) }
            }

            is SettingsEvent.OnNewPasswordChanged -> {
                mutableState.update { it.copy(newPassword = event.password, passwordError = null) }
            }

            is SettingsEvent.OnConfirmNewPasswordChanged -> {
                mutableState.update { it.copy(confirmNewPassword = event.password, passwordError = null) }
            }

            is SettingsEvent.OnSubmitChangePasswordClicked -> submitChangePassword()

            is SettingsEvent.OnDismissPasswordSuccess -> {
                mutableState.update { it.copy(isPasswordChangedSuccess = false) }
            }

            is SettingsEvent.OnSignOutClicked -> {
                if (isSigningOut) return
                isSigningOut = true
                screenModelScope.launch {
                    try {
                        profileJob?.cancel()
                        avatarProcessingJob?.cancel()
                        clearAvatarDrafts()
                        runCatching { signOutUseCase() }
                        mutableState.update { it.copy(isLoggedOut = true) }
                    } finally {
                        isSigningOut = false
                    }
                }
            }

            is SettingsEvent.OnDeleteAccountClicked -> {
                mutableState.update {
                    it.copy(
                        isDeleteAccountDialogVisible = true,
                        deleteAccountPassword = "",
                        deleteAccountError = null,
                        isDeletingAccount = false
                    )
                }
            }

            is SettingsEvent.OnDismissDeleteAccountDialog -> {
                if (mutableState.value.isDeletingAccount) return
                mutableState.update {
                    it.copy(
                        isDeleteAccountDialogVisible = false,
                        deleteAccountPassword = "",
                        deleteAccountError = null
                    )
                }
            }

            is SettingsEvent.OnDeleteAccountPasswordChanged -> {
                mutableState.update {
                    it.copy(deleteAccountPassword = event.password, deleteAccountError = null)
                }
            }

            is SettingsEvent.OnConfirmDeleteAccountWithPassword -> {
                val current = mutableState.value
                if (current.isDeletingAccount) return
                mutableState.update { it.copy(isDeletingAccount = true, deleteAccountError = null) }
                screenModelScope.launch {
                    val result = deleteAccountUseCase.deleteWithPassword(current.deleteAccountPassword)
                    handleDeleteAccountResult(result)
                }
            }

            is SettingsEvent.OnConfirmDeleteAccountWithGoogle -> {
                if (mutableState.value.isDeletingAccount) return
                mutableState.update { it.copy(isDeletingAccount = true, deleteAccountError = null) }
                screenModelScope.launch {
                    val result = deleteAccountUseCase.deleteWithGoogle(event.idToken, event.accessToken)
                    handleDeleteAccountResult(result)
                }
            }

            is SettingsEvent.OnDeleteAccountReauthError -> {
                mutableState.update {
                    it.copy(
                        isDeletingAccount = false,
                        deleteAccountError = event.message
                    )
                }
            }
        }
    }

    private fun openCropperFromBytes(bytes: ByteArray, initialParams: AvatarCropParams) {
        if (bytes.isEmpty()) {
            mutableState.update { it.copy(editProfileError = "Avatar decode failed") }
            return
        }
        avatarProcessingJob?.cancel()
        mutableState.update { it.copy(isProcessingAvatar = true, editProfileError = null) }
        avatarProcessingJob = screenModelScope.launch {
            val preview = withContext(Dispatchers.Default) {
                decodeAvatarPreview(bytes, maxDimension = 1080)
            }
            if (preview != null) {
                pendingCropSourceBytes = bytes
                mutableState.update {
                    it.copy(
                        isProcessingAvatar = false,
                        isAvatarCropperVisible = true,
                        cropperPreview = preview,
                        cropperInitialParams = initialParams,
                        isApplyingCrop = false,
                        editProfileError = null
                    )
                }
            } else {
                mutableState.update {
                    it.copy(
                        isProcessingAvatar = false,
                        editProfileError = "Avatar decode failed"
                    )
                }
            }
        }
    }

    private fun saveChanges() {
        val currentState = mutableState.value
        if (currentState.isSavingChanges || currentState.isProcessingAvatar || currentState.isApplyingCrop) return

        val uid = Firebase.auth.currentUser?.uid ?: return
        val trimmedUsername = currentState.editUsername.trim()
        val trimmedBio = currentState.editBio.trim()
        val selectedGenres = currentState.editFavoriteGenreIds.distinct().take(5)

        if (trimmedUsername.isBlank()) {
            mutableState.update { it.copy(editProfileError = "Fields cannot be empty") }
            return
        }

        val avatarBytesToUpload = croppedAvatarBytes
        val nothingChanged = avatarBytesToUpload == null &&
            trimmedUsername == currentState.username &&
            trimmedBio == currentState.bio &&
            selectedGenres == currentState.favoriteGenreIds

        if (nothingChanged) {
            clearAvatarDrafts()
            hasUserEditedDraft = false
            mutableState.update {
                it.copy(
                    isEditingProfile = false,
                    editProfileError = null
                )
            }
            return
        }

        mutableState.update { it.copy(isSavingChanges = true, editProfileError = null) }

        screenModelScope.launch {
            var uploadedAvatarUrl: String? = null
            var uploadedStoragePath: String? = null

            if (avatarBytesToUpload != null) {
                val uploadResult = uploadAvatarUseCase(uid, avatarBytesToUpload)
                val uploaded = uploadResult.getOrNull()
                if (uploaded == null) {
                    val errorMsg = uploadResult.exceptionOrNull()?.message ?: "Avatar upload failed"
                    mutableState.update {
                        it.copy(
                            isSavingChanges = false,
                            editProfileError = errorMsg
                        )
                    }
                    return@launch
                }
                uploadedAvatarUrl = uploaded.downloadUrl
                uploadedStoragePath = uploaded.storagePath
            }

            val updateResult = updateUserProfileUseCase(
                uid = uid,
                username = trimmedUsername,
                bio = trimmedBio,
                avatarUrl = uploadedAvatarUrl,
                avatarStoragePath = uploadedStoragePath,
                favoriteGenres = selectedGenres
            )

            updateResult.fold(
                onSuccess = { updatedProfile ->
                    clearAvatarDrafts()
                    hasUserEditedDraft = false
                    rawProfileAvatarUrl = updatedProfile.avatarUrl?.takeIf { it.isNotBlank() }
                    val resolvedAvatar = rawProfileAvatarUrl
                        ?: AvatarUrlUtils.buildFallbackAvatarUrl(updatedProfile.username)

                    mutableState.update { state ->
                        state.copy(
                            isEditingProfile = false,
                            isSavingChanges = false,
                            username = updatedProfile.username,
                            bio = updatedProfile.bio.orEmpty(),
                            favoriteGenreIds = updatedProfile.favoriteGenres,
                            avatarUrl = resolvedAvatar,
                            croppedAvatarPreview = null,
                            hasPendingAvatarChange = false,
                            canCenterAvatar = !AvatarUrlUtils.isFallbackAvatarUrl(rawProfileAvatarUrl),
                            editProfileError = null
                        )
                    }
                },
                onFailure = { error ->
                    mutableState.update {
                        it.copy(
                            isSavingChanges = false,
                            editProfileError = error.message ?: "Profile update failed"
                        )
                    }
                }
            )
        }
    }

    private fun submitChangePassword() {
        val currentState = mutableState.value
        if (currentState.isSavingPassword) return
        mutableState.update { it.copy(isSavingPassword = true, passwordError = null) }

        screenModelScope.launch {
            val result = changePasswordUseCase(
                currentPassword = currentState.currentPassword,
                newPassword = currentState.newPassword,
                confirmNewPassword = currentState.confirmNewPassword
            )
            result.onSuccess {
                mutableState.update {
                    it.copy(
                        isSavingPassword = false,
                        isChangingPassword = false,
                        currentPassword = "",
                        newPassword = "",
                        confirmNewPassword = "",
                        passwordError = null,
                        isPasswordChangedSuccess = true
                    )
                }
            }.onFailure { error ->
                mutableState.update {
                    it.copy(
                        isSavingPassword = false,
                        passwordError = error.message ?: "Unknown error"
                    )
                }
            }
        }
    }

    private fun handleDeleteAccountResult(result: Result<Unit>) {
        result.onSuccess {
            profileJob?.cancel()
            avatarProcessingJob?.cancel()
            clearAvatarDrafts()
            mutableState.update {
                it.copy(
                    isDeletingAccount = false,
                    isDeleteAccountDialogVisible = false,
                    deleteAccountPassword = "",
                    deleteAccountError = null,
                    isLoggedOut = true
                )
            }
        }.onFailure { error ->
            mutableState.update {
                it.copy(
                    isDeletingAccount = false,
                    deleteAccountError = error.message ?: "Unknown error"
                )
            }
        }
    }

    private fun clearAvatarDrafts() {
        pendingCropSourceBytes = null
        confirmedRawAvatarBytes = null
        confirmedCropParams = AvatarCropParams.CENTERED
        croppedAvatarBytes = null
    }
}
