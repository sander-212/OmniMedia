package dev.sander212.omnimedia.features.profile.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.auth.domain.usecase.ChangePasswordUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.GetUserFriendsUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveFriendsUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.usecase.GetUserReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.RemoveUserReviewUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.GetUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UpdateUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UploadAvatarUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

class ProfileScreenModel(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val updateUserProfileUseCase: UpdateUserProfileUseCase,
    private val uploadAvatarUseCase: UploadAvatarUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val authRepository: AuthRepository,
    private val signOutUseCase: SignOutUseCase,
    private val changePasswordUseCase: ChangePasswordUseCase,
    private val getUserReviewsUseCase: GetUserReviewsUseCase,
    private val removeUserReviewUseCase: RemoveUserReviewUseCase,
    private val observeFriendsUseCase: ObserveFriendsUseCase,
    private val getUserFriendsUseCase: GetUserFriendsUseCase
) : StateScreenModel<ProfileState>(ProfileState()) {

    private var libraryStatsJob: Job? = null
    private var friendsJob: Job? = null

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
        loadUserProfile(showLoading = mutableState.value.username.isBlank())
        observeLibraryStats()
        observeFriends()
    }

    private fun loadUserProfile(showLoading: Boolean) {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            mutableState.update { it.copy(isLoading = false) }
            return
        }

        screenModelScope.launch {
            if (showLoading) {
                mutableState.update { it.copy(isLoading = true) }
            }

            val isEmailUser = authRepository.isEmailPasswordUser()
            val result = getUserProfileUseCase(currentUser.uid)
            result.onSuccess { profile ->
                val validGenreIds = allGenreOptions.map { it.id }.toSet()
                mutableState.update { state ->
                    state.copy(
                        isLoading = false,
                        isEmailPasswordUser = isEmailUser,
                        username = profile.username,
                        bio = profile.bio ?: "",
                        avatarUrl = profile.avatarUrl
                            ?: "https://ui-avatars.com/api/?name=${profile.username}&background=5A75B3&color=fff&size=256",
                        favoriteGenreIds = profile.favoriteGenres.filter { it in validGenreIds }.take(5)
                    )
                }
            }.onFailure {
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        isEmailPasswordUser = isEmailUser
                    )
                }
            }

            getUserFriendsUseCase(currentUser.uid).onSuccess { loadedFriends ->
                mutableState.update { state ->
                    state.copy(
                        friends = loadedFriends,
                        friendsAvatars = loadedFriends.map { it.avatarUrl }
                    )
                }
            }

            getUserReviewsUseCase(currentUser.uid).onSuccess { userReviews ->
                val reviewPreviews = userReviews.map { rev ->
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
                mutableState.update { it.copy(reviews = reviewPreviews) }
            }
        }
    }

    private fun observeFriends() {
        friendsJob?.cancel()
        friendsJob = screenModelScope.launch {
            observeFriendsUseCase()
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
        libraryStatsJob?.cancel()
        libraryStatsJob = screenModelScope.launch {
            getLibraryItemsUseCase(currentUid)
                .catch { /* Ignore PERMISSION_DENIED when user signs out */ }
                .collectLatest { items ->
                    val moviesCount = items.count { it.mediaType == MediaType.MOVIE.name }
                    val seriesCount = items.count { it.mediaType == MediaType.SERIAL.name }
                    val animeCount = items.count { it.mediaType == MediaType.ANIME.name }

                    val totalWatchedCount = items.size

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
                    // Видаляємо лише текст відгуку, залишаючи оцінку фільму незмінною
                    removeUserReviewUseCase.deleteReviewTextOnly(target.mediaId, target.mediaType)
                }
            }

            is ProfileEvent.OnSignOutClicked -> {
                screenModelScope.launch {
                    libraryStatsJob?.cancel()
                    friendsJob?.cancel()
                    signOutUseCase()
                    mutableState.update { it.copy(isLoggedOut = true) }
                }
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
