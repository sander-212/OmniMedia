package dev.sander212.omnimedia.features.profile.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.user.domain.usecase.GetUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UpdateUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UploadAvatarUseCase
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileScreenModel(
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val updateUserProfileUseCase: UpdateUserProfileUseCase,
    private val uploadAvatarUseCase: UploadAvatarUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase
) : StateScreenModel<ProfileState>(ProfileState()) {

    init {
        loadUserProfile()
        observeLibraryStats()
    }

    private fun loadUserProfile() {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null) {
            mutableState.update { it.copy(isLoading = false) }
            return
        }

        screenModelScope.launch {
            mutableState.update { it.copy(isLoading = true) }

            val result = getUserProfileUseCase(currentUser.uid)
            result.onSuccess { profile ->
                mutableState.update { state ->
                    state.copy(
                        isLoading = false,
                        username = profile.username,
                        bio = profile.bio ?: "Розкажіть трохи про себе... Натисніть іконку редагування, щоб додати опис.",
                        avatarUrl = profile.avatarUrl ?: "https://ui-avatars.com/api/?name=${profile.username}&background=5A75B3&color=fff&size=256"
                    )
                }
            }.onFailure {
                mutableState.update { it.copy(isLoading = false) }
            }
        }
    }

    private fun observeLibraryStats() {
        screenModelScope.launch {
            getLibraryItemsUseCase().collectLatest { items ->
                val watchedAndFavoriteItems = items.filter {
                    it.listType == LibraryListType.WATCHED || it.listType == LibraryListType.FAVORITES
                }

                val moviesCount = watchedAndFavoriteItems.count { it.mediaType == MediaType.MOVIE.name }
                val seriesCount = watchedAndFavoriteItems.count { it.mediaType == MediaType.SERIAL.name }
                val animeCount = watchedAndFavoriteItems.count { it.mediaType == MediaType.ANIME.name }

                val totalWatchedCount = watchedAndFavoriteItems.size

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
                        selectedAvatarBytes = null
                    )
                }
            }
            is ProfileEvent.OnSettingsClicked -> { /* Навігація */ }
            is ProfileEvent.OnShareClicked -> { /* Поширення */ }
            is ProfileEvent.OnDismissEditDialog -> {
                mutableState.update { it.copy(isEditingProfile = false) }
            }
            is ProfileEvent.OnUsernameChanged -> {
                mutableState.update { it.copy(editUsername = event.name) }
            }
            is ProfileEvent.OnBioChanged -> {
                mutableState.update { it.copy(editBio = event.bio) }
            }
            is ProfileEvent.OnAvatarSelected -> {
                mutableState.update { it.copy(selectedAvatarBytes = event.bytes) }
            }
            is ProfileEvent.OnSaveChangesClicked -> saveChanges()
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
                username = currentState.editUsername,
                bio = currentState.editBio,
                avatarUrl = newAvatarUrl
            )

            updateResult.onSuccess {
                mutableState.update { state ->
                    state.copy(
                        isEditingProfile = false,
                        isSavingChanges = false,
                        username = state.editUsername,
                        bio = state.editBio,
                        avatarUrl = newAvatarUrl ?: state.avatarUrl
                    )
                }
            }.onFailure {
                mutableState.update { it.copy(isSavingChanges = false) }
            }
        }
    }
}