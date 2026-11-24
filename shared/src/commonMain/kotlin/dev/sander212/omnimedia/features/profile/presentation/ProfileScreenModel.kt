package dev.sander212.omnimedia.features.profile.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.auth.domain.usecase.ChangePasswordUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.DeleteAccountUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveFriendsUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.review.domain.usecase.GetUserReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.RemoveUserReviewUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.GetUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UpdateUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UploadAvatarUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import kotlin.time.Clock

class ProfileScreenModel(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val updateUserProfileUseCase: UpdateUserProfileUseCase,
    private val uploadAvatarUseCase: UploadAvatarUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val authRepository: AuthRepository,
    private val signOutUseCase: SignOutUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val deleteAccountUseCase: DeleteAccountUseCase,
    private val getUserReviewsUseCase: GetUserReviewsUseCase,
    private val removeUserReviewUseCase: RemoveUserReviewUseCase,
    private val observeFriendsUseCase: ObserveFriendsUseCase,
    private val reviewRepository: ReviewRepository
) : StateScreenModel<ProfileState>(ProfileState()) {

    private var libraryStatsJob: Job? = null
    private var friendsJob: Job? = null
    private var observingLibraryUid: String? = null
    private var observingFriendsUid: String? = null
    private var lastLoadedUid: String? = null
    private var lastLoadedAtMs: Long = 0L
    private var lastLoadedReviewsVersion: Long = -1L

    companion object {
        private const val PROFILE_REFRESH_TTL_MS = 60_000L
    }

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

    init {
        mutableState.update {
            it.copy(
                availableGenres = allGenreOptions,
                isEmailPasswordUser = authRepository.isEmailPasswordUser()
            )
        }
        loadUserProfile(showLoading = true)
        observeLibraryStats()
        observeFriends()
    }

    fun refreshProfile() {
        val currentUid = Firebase.auth.currentUser?.uid ?: return
        val now = Clock.System.now().toEpochMilliseconds()
        val currentReviewsVersion = reviewRepository.reviewsVersion.value
        val needsProfileReload = lastLoadedUid != currentUid ||
            lastLoadedReviewsVersion != currentReviewsVersion ||
            (now - lastLoadedAtMs) > PROFILE_REFRESH_TTL_MS ||
            mutableState.value.username.isBlank()

        if (needsProfileReload) {
            loadUserProfile(showLoading = mutableState.value.username.isBlank())
        }
        observeLibraryStats()
        observeFriends()
    }

    private fun loadUserProfile(showLoading: Boolean) {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            mutableState.update { it.copy(isLoading = false) }
            return
        }

        lastLoadedUid = currentUser.uid
        lastLoadedAtMs = Clock.System.now().toEpochMilliseconds()
        lastLoadedReviewsVersion = reviewRepository.reviewsVersion.value

        screenModelScope.launch {
            if (showLoading) {
                mutableState.update { it.copy(isLoading = true) }
            }

            val isEmailUser = authRepository.isEmailPasswordUser()
            val profileDeferred = async { getUserProfileUseCase(currentUser.uid) }
            val reviewsDeferred = async { getUserReviewsUseCase(currentUser.uid) }

            val profileResult = profileDeferred.await()
            val reviewsResult = reviewsDeferred.await()

            val validGenreIds = allGenreOptions.map { it.id }.toSet()

            val reviewPreviews = reviewsResult.getOrNull()?.map { rev ->
                val typeLabel = when (rev.mediaType) {
                    MediaType.MOVIE -> "Movie"
                    MediaType.SERIAL -> "Series"
                    MediaType.ANIME -> "Anime"
                }
                val yearPart = if (rev.mediaYear.isNotBlank()) "${rev.mediaYear} • $typeLabel" else typeLabel
                ReviewPreview(
                    mediaId = rev.mediaId,
                    mediaType = rev.mediaType,
                    title = rev.mediaTitle,
                    releaseYear = rev.mediaYear,
                    posterUrl = rev.posterUrl,
                    yearType = yearPart,
                    rating = rev.rating,
                    text = rev.text,
                    containsSpoilers = rev.containsSpoilers,
                    timeAgo = "",
                    likes = rev.likesCount
                )
            }

            mutableState.update { state ->
                val profile = profileResult.getOrNull()
                state.copy(
                    isLoading = false,
                    isEmailPasswordUser = isEmailUser,
                    username = profile?.username ?: state.username,
                    bio = profile?.bio ?: state.bio,
                    avatarUrl = if (profile != null) {
                        profile.avatarUrl
                            ?: "https://ui-avatars.com/api/?name=${profile.username}&background=5A75B3&color=fff&size=256"
                    } else {
                        state.avatarUrl
                    },
                    favoriteGenreIds = profile?.favoriteGenres?.filter { it in validGenreIds }?.take(5)
                        ?: state.favoriteGenreIds,
                    reviews = reviewPreviews ?: state.reviews
                )
            }
        }
    }

    private fun observeFriends() {
        val currentUid = Firebase.auth.currentUser?.uid ?: return
        if (observingFriendsUid == currentUid && friendsJob?.isActive == true) return
        observingFriendsUid = currentUid
        friendsJob?.cancel()
        friendsJob = screenModelScope.launch {
            observeFriendsUseCase(currentUid)
                .catch { /* Ignore */ }
                .collectLatest { friends ->
                    mutableState.update { state ->
                        state.copy(
                            friends = friends,
                            friendsAvatars = friends.map { it.avatarUrl }
                        )
                    }
                }
        }
    }

    private fun observeLibraryStats() {
        val currentUid = Firebase.auth.currentUser?.uid ?: return
        if (observingLibraryUid == currentUid && libraryStatsJob?.isActive == true) return
        observingLibraryUid = currentUid
        libraryStatsJob?.cancel()
        libraryStatsJob = screenModelScope.launch {
            getLibraryItemsUseCase(currentUid)
                .catch { /* Ignore PERMISSION_DENIED when user signs out */ }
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

    fun onEvent(event: ProfileEvent) {
        when (event) {
            is ProfileEvent.OnEditProfileClicked -> {
                mutableState.update {
                    it.copy(
                        isEditingProfile = true,
                        editUsername = it.username,
                        editBio = it.bio,
                        editFavoriteGenreIds = it.favoriteGenreIds,
                        selectedAvatarBytes = null
                    )
                }
            }
            is ProfileEvent.OnShareClicked -> { /* Share */ }
            is ProfileEvent.OnDismissEditDialog -> {
                mutableState.update { it.copy(isEditingProfile = false) }
            }
            is ProfileEvent.OnUsernameChanged -> {
                mutableState.update { it.copy(editUsername = event.name) }
            }
            is ProfileEvent.OnBioChanged -> {
                mutableState.update { it.copy(editBio = event.bio) }
            }
            is ProfileEvent.OnToggleFavoriteGenre -> {
                mutableState.update { state ->
                    val current = state.editFavoriteGenreIds.toMutableList()
                    if (current.contains(event.genreId)) {
                        current.remove(event.genreId)
                    } else if (current.size < 5) {
                        current.add(event.genreId)
                    }
                    state.copy(editFavoriteGenreIds = current)
                }
            }
            is ProfileEvent.OnAvatarSelected -> {
                mutableState.update { it.copy(selectedAvatarBytes = event.bytes) }
            }
            is ProfileEvent.OnSaveChangesClicked -> saveChanges()

            is ProfileEvent.OnChangePasswordClicked -> {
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
            is ProfileEvent.OnDismissPasswordDialog -> {
                mutableState.update {
                    it.copy(
                        isChangingPassword = false,
                        passwordError = null
                    )
                }
            }
            is ProfileEvent.OnCurrentPasswordChanged -> {
                mutableState.update { it.copy(currentPassword = event.password, passwordError = null) }
            }
            is ProfileEvent.OnNewPasswordChanged -> {
                mutableState.update { it.copy(newPassword = event.password, passwordError = null) }
            }
            is ProfileEvent.OnConfirmNewPasswordChanged -> {
                mutableState.update { it.copy(confirmNewPassword = event.password, passwordError = null) }
            }
            is ProfileEvent.OnSubmitChangePasswordClicked -> submitChangePassword()
            is ProfileEvent.OnDismissPasswordSuccess -> {
                mutableState.update { it.copy(isPasswordChangedSuccess = false) }
            }

            is ProfileEvent.OnRequestDeleteReview -> {
                mutableState.update { it.copy(reviewToDelete = event.review) }
            }
            is ProfileEvent.OnDismissDeleteReviewDialog -> {
                mutableState.update { it.copy(reviewToDelete = null) }
            }
            is ProfileEvent.OnConfirmDeleteReview -> {
                val target = mutableState.value.reviewToDelete ?: return
                mutableState.update { state ->
                    state.copy(
                        reviewToDelete = null,
                        reviews = state.reviews.filterNot {
                            it.mediaId == target.mediaId && it.mediaType == target.mediaType
                        }
                    )
                }
                screenModelScope.launch {
                    removeUserReviewUseCase.deleteReviewTextOnly(target.mediaId, target.mediaType)
                }
            }

            is ProfileEvent.OnSignOutClicked -> {
                screenModelScope.launch {
                    stopObservationAndResetSession()
                    signOutUseCase()
                    mutableState.update { it.copy(isLoggedOut = true) }
                }
            }

            is ProfileEvent.OnDeleteAccountClicked -> {
                mutableState.update {
                    it.copy(
                        isDeleteAccountDialogVisible = true,
                        deleteAccountPassword = "",
                        deleteAccountError = null,
                        isDeletingAccount = false
                    )
                }
            }

            is ProfileEvent.OnDismissDeleteAccountDialog -> {
                if (mutableState.value.isDeletingAccount) return
                mutableState.update {
                    it.copy(
                        isDeleteAccountDialogVisible = false,
                        deleteAccountPassword = "",
                        deleteAccountError = null
                    )
                }
            }

            is ProfileEvent.OnDeleteAccountPasswordChanged -> {
                mutableState.update {
                    it.copy(deleteAccountPassword = event.password, deleteAccountError = null)
                }
            }

            is ProfileEvent.OnConfirmDeleteAccountWithPassword -> {
                val current = mutableState.value
                if (current.isDeletingAccount) return
                mutableState.update { it.copy(isDeletingAccount = true, deleteAccountError = null) }
                screenModelScope.launch {
                    val result = deleteAccountUseCase.deleteWithPassword(current.deleteAccountPassword)
                    handleDeleteAccountResult(result)
                }
            }

            is ProfileEvent.OnConfirmDeleteAccountWithGoogle -> {
                if (mutableState.value.isDeletingAccount) return
                mutableState.update { it.copy(isDeletingAccount = true, deleteAccountError = null) }
                screenModelScope.launch {
                    val result = deleteAccountUseCase.deleteWithGoogle(event.idToken, event.accessToken)
                    handleDeleteAccountResult(result)
                }
            }

            is ProfileEvent.OnDeleteAccountReauthError -> {
                mutableState.update {
                    it.copy(
                        isDeletingAccount = false,
                        deleteAccountError = event.message
                    )
                }
            }
        }
    }

    private fun stopObservationAndResetSession() {
        libraryStatsJob?.cancel()
        friendsJob?.cancel()
        observingLibraryUid = null
        observingFriendsUid = null
        lastLoadedUid = null
        lastLoadedAtMs = 0L
        lastLoadedReviewsVersion = -1L
    }

    private fun handleDeleteAccountResult(result: Result<Unit>) {
        result.onSuccess {
            stopObservationAndResetSession()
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

    private fun submitChangePassword() {
        val currentState = mutableState.value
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

    private fun saveChanges() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        val currentState = mutableState.value

        mutableState.update { it.copy(isSavingChanges = true) }

        screenModelScope.launch {
            var newAvatarUrl: String? = null

            if (currentState.selectedAvatarBytes != null) {
                uploadAvatarUseCase(uid, currentState.selectedAvatarBytes).onSuccess { url ->
                    newAvatarUrl = url
                }
            }

            val updateResult = updateUserProfileUseCase(
                uid = uid,
                username = currentState.editUsername.trim(),
                bio = currentState.editBio.trim(),
                avatarUrl = newAvatarUrl,
                favoriteGenres = currentState.editFavoriteGenreIds
            )

            updateResult.onSuccess {
                mutableState.update { state ->
                    state.copy(
                        isEditingProfile = false,
                        isSavingChanges = false,
                        username = state.editUsername.trim(),
                        bio = state.editBio.trim(),
                        favoriteGenreIds = state.editFavoriteGenreIds,
                        avatarUrl = newAvatarUrl ?: state.avatarUrl
                    )
                }
            }.onFailure {
                mutableState.update { it.copy(isSavingChanges = false) }
            }
        }
    }
}
