package dev.sander212.omnimedia.features.profile.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.core.utils.AvatarUrlUtils
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveFriendsUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.review.domain.usecase.GetUserReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.RemoveUserReviewUseCase
import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.usecase.GetCachedUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.ObserveUserProfileUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class ProfileScreenModel(
    private val observeUserProfileUseCase: ObserveUserProfileUseCase,
    private val getCachedUserProfileUseCase: GetCachedUserProfileUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val getUserReviewsUseCase: GetUserReviewsUseCase,
    private val removeUserReviewUseCase: RemoveUserReviewUseCase,
    private val observeFriendsUseCase: ObserveFriendsUseCase,
    private val reviewRepository: ReviewRepository
) : StateScreenModel<ProfileState>(ProfileState()) {

    private var profileJob: Job? = null
    private var libraryStatsJob: Job? = null
    private var friendsJob: Job? = null
    private var observingProfileUid: String? = null
    private var observingLibraryUid: String? = null
    private var observingFriendsUid: String? = null
    private var lastLoadedReviewsUid: String? = null
    private var lastLoadedReviewsVersion: Long = -1L

    init {
        seedFromCacheIfAvailable()
        refreshProfile()
    }

    private fun seedFromCacheIfAvailable() {
        val currentUid = Firebase.auth.currentUser?.uid ?: return
        val cached = getCachedUserProfileUseCase(currentUid) ?: return
        applyUserProfile(cached)
    }

    fun refreshProfile() {
        val currentUid = Firebase.auth.currentUser?.uid
        if (currentUid == null) {
            mutableState.update { it.copy(isLoading = false) }
            return
        }

        if (observingProfileUid != currentUid) {
            seedFromCacheIfAvailable()
        }

        observeOwnProfile(currentUid)
        observeLibraryStats(currentUid)
        observeFriends(currentUid)
        refreshReviewsIfNeeded(currentUid)
    }

    private fun observeOwnProfile(uid: String) {
        if (observingProfileUid == uid && profileJob?.isActive == true) return
        observingProfileUid = uid
        profileJob?.cancel()
        profileJob = screenModelScope.launch {
            observeUserProfileUseCase(uid)
                .catch {
                    mutableState.update { it.copy(isLoading = false) }
                }
                .collectLatest { profile ->
                    if (profile != null) {
                        applyUserProfile(profile)
                    } else {
                        mutableState.update { it.copy(isLoading = false) }
                    }
                }
        }
    }

    private fun applyUserProfile(profile: UserProfile) {
        val resolvedAvatar = profile.avatarUrl?.takeIf { it.isNotBlank() }
            ?: AvatarUrlUtils.buildFallbackAvatarUrl(profile.username)

        mutableState.update { state ->
            state.copy(
                isLoading = false,
                username = profile.username,
                bio = profile.bio.orEmpty(),
                avatarUrl = resolvedAvatar,
                favoriteGenreIds = profile.favoriteGenres
                    .filter { it in ProfileGenreOptions.VALID_IDS }
                    .distinct()
                    .take(5)
            )
        }
    }

    private fun refreshReviewsIfNeeded(uid: String) {
        val currentReviewsVersion = reviewRepository.reviewsVersion.value
        val needsReload = lastLoadedReviewsUid != uid ||
            lastLoadedReviewsVersion != currentReviewsVersion

        if (!needsReload) return
        lastLoadedReviewsUid = uid
        lastLoadedReviewsVersion = currentReviewsVersion

        screenModelScope.launch {
            val reviewsResult = getUserReviewsUseCase(uid)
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
                    likes = rev.likesCount,
                    isMovie = rev.isMovie
                )
            }
            if (reviewPreviews != null) {
                mutableState.update { it.copy(reviews = reviewPreviews) }
            }
        }
    }

    private fun observeFriends(uid: String) {
        if (observingFriendsUid == uid && friendsJob?.isActive == true) return
        observingFriendsUid = uid
        friendsJob?.cancel()
        friendsJob = screenModelScope.launch {
            observeFriendsUseCase(uid)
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

    private fun observeLibraryStats(uid: String) {
        if (observingLibraryUid == uid && libraryStatsJob?.isActive == true) return
        observingLibraryUid = uid
        libraryStatsJob?.cancel()
        libraryStatsJob = screenModelScope.launch {
            getLibraryItemsUseCase(uid)
                .catch { /* Ignore PERMISSION_DENIED when user signs out */ }
                .collectLatest { items ->
                    val countedItems = items.filter {
                        it.listType == LibraryListType.WATCHED || it.listType == LibraryListType.FAVORITES
                    }
                    val moviesCount = countedItems.count { it.mediaType == MediaType.MOVIE.name }
                    val seriesCount = countedItems.count { it.mediaType == MediaType.SERIAL.name }
                    val animeCount = countedItems.count { it.mediaType == MediaType.ANIME.name }

                    mutableState.update { state ->
                        state.copy(
                            stats = UserStats(
                                movies = moviesCount,
                                series = seriesCount,
                                anime = animeCount,
                                totalWatched = countedItems.size
                            )
                        )
                    }
                }
        }
    }

    fun onEvent(event: ProfileEvent) {
        when (event) {
            is ProfileEvent.OnShareClicked -> { /* Handled in screen */ }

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
                            it.mediaId == target.mediaId &&
                                it.mediaType == target.mediaType &&
                                it.isMovie == target.isMovie
                        }
                    )
                }
                screenModelScope.launch {
                    removeUserReviewUseCase.deleteReviewTextOnly(
                        mediaId = target.mediaId,
                        mediaType = target.mediaType,
                        isMovie = target.isMovie
                    )
                }
            }
        }
    }
}
