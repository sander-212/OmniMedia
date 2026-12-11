package dev.sander212.omnimedia.features.discover.presentation

import androidx.compose.ui.graphics.Color
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverCardItem
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverFilters
import dev.sander212.omnimedia.features.discover.domain.usecase.GetDiscoverCandidatesUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.AddMediaToListUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaDetailUseCase
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.search.presentation.GenreUiModel
import dev.sander212.omnimedia.features.user.domain.usecase.GetUserProfileUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import kotlin.random.Random

class DiscoverScreenModel(
    private val getDiscoverCandidatesUseCase: GetDiscoverCandidatesUseCase,
    private val getMediaDetailUseCase: GetMediaDetailUseCase,
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val addMediaToListUseCase: AddMediaToListUseCase,
    private val reviewRepository: ReviewRepository
) : StateScreenModel<DiscoverState>(DiscoverState()) {

    companion object {
        const val MAX_GENRES = 5
    }

    private val masterGenres = listOf(
        GenreUiModel(28, Res.string.genre_action, Color(0xFFD32F2F)),
        GenreUiModel(12, Res.string.genre_adventure, Color(0xFFF57C00)),
        GenreUiModel(16, Res.string.genre_animation, Color(0xFF2E7D32)),
        GenreUiModel(35, Res.string.genre_comedy, Color(0xFFF57F17)),
        GenreUiModel(80, Res.string.genre_crime, Color(0xFF1565C0)),
        GenreUiModel(99, Res.string.genre_documentary, Color(0xFF6A1B9A)),
        GenreUiModel(18, Res.string.genre_drama, Color(0xFF00838F)),
        GenreUiModel(10751, Res.string.genre_family, Color(0xFF0277BD)),
        GenreUiModel(14, Res.string.genre_fantasy, Color(0xFF4527A0)),
        GenreUiModel(36, Res.string.genre_history, Color(0xFF4E342E)),
        GenreUiModel(27, Res.string.genre_horror, Color(0xFF37474F)),
        GenreUiModel(10402, Res.string.genre_music, Color(0xFFC2185B)),
        GenreUiModel(9648, Res.string.genre_mystery, Color(0xFF283593)),
        GenreUiModel(10749, Res.string.genre_romance, Color(0xFFD84315)),
        GenreUiModel(878, Res.string.genre_scifi, Color(0xFF00695C)),
        GenreUiModel(53, Res.string.genre_thriller, Color(0xFF424242)),
        GenreUiModel(10752, Res.string.genre_war, Color(0xFF558B2F)),
        GenreUiModel(37, Res.string.genre_western, Color(0xFF6D4C41)),
        GenreUiModel(10762, Res.string.genre_kids, Color(0xFFE91E63))
    )

    private val animeExcludedGenreIds = setOf(16, 99, 37)

    private var pagesOrder: List<Int> = emptyList()
    private var nextPagePointer: Int = 0
    private val seenMediaKeys = mutableSetOf<String>()
    private val prefetchedDetailKeys = mutableSetOf<String>()
    private var libraryMediaKeys: Set<String> = emptySet()
    private var didPreselectProfileGenres = false
    private var sessionToken: Long = 0L
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null
    private val prefetchJobs = mutableListOf<Job>()

    init {
        mutableState.update {
            it.copy(availableGenres = getGenresForCategory(0))
        }
        loadUserPreferences()
        observeUserLibrary()
    }

    private fun getGenresForCategory(categoryIndex: Int): List<GenreUiModel> {
        return when (categoryIndex) {
            3 -> masterGenres.filterNot { it.id in animeExcludedGenreIds }
            else -> masterGenres
        }
    }

    private fun loadUserPreferences() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        screenModelScope.launch {
            getUserProfileUseCase(uid).onSuccess { profile ->
                val validIds = masterGenres.map { it.id }.toSet()
                val favs = profile.favoriteGenres.filter { it in validIds }.take(MAX_GENRES)
                mutableState.update { current ->
                    val allowedIds = current.availableGenres.map { it.id }.toSet()
                    val shouldPrefill = !didPreselectProfileGenres && current.selectedGenres.isEmpty() && favs.isNotEmpty()
                    if (shouldPrefill) didPreselectProfileGenres = true
                    current.copy(
                        profileFavoriteGenres = favs,
                        selectedGenres = if (shouldPrefill) favs.filter { it in allowedIds }.toSet() else current.selectedGenres
                    )
                }
            }
        }
    }

    private fun observeUserLibrary() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        screenModelScope.launch {
            getLibraryItemsUseCase(uid)
                .catch { /* Ignore when user logs out */ }
                .collectLatest { items ->
                    libraryMediaKeys = items.map { it.canonicalKey }.toSet()
                    val planKeys = items
                        .filter { it.listType == LibraryListType.PLAN_TO_WATCH }
                        .map { it.canonicalKey }
                        .toSet()
                    mutableState.update { it.copy(addedToPlanKeys = planKeys) }
                }
        }
    }

    fun onEvent(event: DiscoverEvent) {
        when (event) {
            is DiscoverEvent.OnCategorySelected -> {
                val allowedGenres = getGenresForCategory(event.index)
                val allowedIds = allowedGenres.map { it.id }.toSet()
                mutableState.update { state ->
                    state.copy(
                        categoryIndex = event.index,
                        availableGenres = allowedGenres,
                        selectedGenres = state.selectedGenres.intersect(allowedIds)
                    )
                }
            }

            is DiscoverEvent.OnToggleGenre -> {
                mutableState.update { state ->
                    val updated = state.selectedGenres.toMutableSet()
                    if (updated.contains(event.genreId)) {
                        updated.remove(event.genreId)
                    } else if (updated.size < MAX_GENRES) {
                        updated.add(event.genreId)
                    }
                    state.copy(selectedGenres = updated)
                }
            }

            DiscoverEvent.OnApplyProfileGenres -> {
                mutableState.update { state ->
                    val allowedIds = state.availableGenres.map { it.id }.toSet()
                    val profileSet = state.profileFavoriteGenres
                        .filter { it in allowedIds }
                        .take(MAX_GENRES)
                        .toSet()
                    state.copy(selectedGenres = profileSet)
                }
            }

            is DiscoverEvent.OnToggleDecade -> {
                mutableState.update { state ->
                    val updated = state.selectedDecades.toMutableSet()
                    if (updated.contains(event.decade)) {
                        updated.remove(event.decade)
                    } else {
                        updated.add(event.decade)
                    }
                    state.copy(selectedDecades = updated, exactYear = "")
                }
            }

            is DiscoverEvent.OnExactYearChanged -> {
                mutableState.update {
                    it.copy(exactYear = event.year, selectedDecades = emptySet())
                }
            }

            is DiscoverEvent.OnRatingSourceSelected -> {
                mutableState.update { it.copy(ratingSource = event.source) }
            }

            is DiscoverEvent.OnMinRatingSelected -> {
                mutableState.update { it.copy(minRating = event.rating) }
            }

            is DiscoverEvent.OnToggleExcludeLibrary -> {
                mutableState.update { it.copy(excludeLibraryItems = event.exclude) }
            }

            DiscoverEvent.OnResetFilters -> {
                mutableState.update { state ->
                    state.copy(
                        categoryIndex = 0,
                        availableGenres = getGenresForCategory(0),
                        selectedGenres = emptySet(),
                        selectedDecades = emptySet(),
                        exactYear = "",
                        ratingSource = dev.sander212.omnimedia.features.discover.domain.model.DiscoverRatingSource.TMDB,
                        minRating = 0.0,
                        excludeLibraryItems = true
                    )
                }
            }

            DiscoverEvent.OnStartSwiping,
            DiscoverEvent.OnSwipeAgain,
            DiscoverEvent.OnRetryLoading -> startNewSession()

            DiscoverEvent.OnBackToSetup -> {
                sessionToken++
                loadJob?.cancel()
                loadMoreJob?.cancel()
                cancelPrefetchJobs()
                mutableState.update {
                    it.copy(
                        stage = DiscoverStage.SETUP,
                        isLoadingDeck = false,
                        isLoadingMore = false,
                        error = null
                    )
                }
            }

            DiscoverEvent.OnShowPartialMatches -> {
                if (state.value.likedItems.isNotEmpty()) {
                    mutableState.update { it.copy(stage = DiscoverStage.MATCHED) }
                }
            }

            DiscoverEvent.OnSwipeRight -> handleSwipeRight()
            DiscoverEvent.OnSwipeLeft -> handleSwipeLeft()

            DiscoverEvent.OnSurpriseMeClicked -> pickRandomWinner()
            is DiscoverEvent.OnAddToPlanToWatch -> addToPlanToWatch(event.item)
        }
    }

    private fun currentFilters(): DiscoverFilters {
        val current = state.value
        return DiscoverFilters(
            categoryIndex = current.categoryIndex,
            genres = current.selectedGenres,
            decades = current.selectedDecades,
            exactYear = current.exactYear,
            ratingSource = current.ratingSource,
            minRating = current.minRating,
            excludeLibraryItems = current.excludeLibraryItems
        )
    }

    private fun startNewSession() {
        val currentToken = ++sessionToken
        loadJob?.cancel()
        loadMoreJob?.cancel()
        cancelPrefetchJobs()
        pagesOrder = (1..3).shuffled() + (4..8).shuffled() + (9..15).shuffled()
        nextPagePointer = 0
        seenMediaKeys.clear()
        prefetchedDetailKeys.clear()

        mutableState.update {
            it.copy(
                stage = DiscoverStage.SWIPING,
                deck = emptyList(),
                currentIndex = 0,
                likedItems = emptyList(),
                isLoadingDeck = true,
                isLoadingMore = false,
                hasReachedEnd = false,
                error = null,
                highlightedWinnerKey = null
            )
        }

        loadJob = screenModelScope.launch {
            if (reviewRepository.mediaRatingsFlow.value.isEmpty()) {
                runCatching { reviewRepository.refreshAllRatings() }
            }

            val accumulated = mutableListOf<DiscoverCardItem>()
            var lastError: Throwable? = null
            var hadSuccess = false
            var attempts = 0

            while (
                accumulated.size < 8 &&
                nextPagePointer < pagesOrder.size &&
                (attempts < 3 || (accumulated.isEmpty() && attempts < 6))
            ) {
                val page = pagesOrder[nextPagePointer++]
                attempts++
                val result = getDiscoverCandidatesUseCase(
                    filters = currentFilters(),
                    page = page,
                    omniRatingsMap = reviewRepository.mediaRatingsFlow.value
                )
                if (currentToken != sessionToken) return@launch
                result.onSuccess { items ->
                    hadSuccess = true
                    val filtered = filterOutSeenAndLibrary(items, accumulated)
                    accumulated.addAll(filtered)
                }.onFailure { err ->
                    lastError = err
                }
            }

            if (currentToken != sessionToken) return@launch

            if (accumulated.isEmpty() && !hadSuccess && lastError != null) {
                mutableState.update {
                    it.copy(
                        isLoadingDeck = false,
                        error = lastError.message ?: "Loading error"
                    )
                }
                return@launch
            }

            mutableState.update {
                it.copy(
                    deck = accumulated,
                    currentIndex = 0,
                    isLoadingDeck = false,
                    hasReachedEnd = nextPagePointer >= pagesOrder.size,
                    error = null
                )
            }
            if (accumulated.isNotEmpty()) {
                prefetchDetailsAround(0)
            }
        }
    }

    private fun loadMoreCandidates() {
        val current = state.value
        if (current.isLoadingMore || current.hasReachedEnd) return
        if (nextPagePointer >= pagesOrder.size) {
            mutableState.update { it.copy(hasReachedEnd = true) }
            return
        }

        val currentToken = sessionToken
        mutableState.update { it.copy(isLoadingMore = true) }
        loadMoreJob?.cancel()
        loadMoreJob = screenModelScope.launch {
            val newlyAdded = mutableListOf<DiscoverCardItem>()
            var lastError: Throwable? = null
            var hadSuccess = false
            var attempts = 0

            while (
                newlyAdded.size < 6 &&
                nextPagePointer < pagesOrder.size &&
                (attempts < 3 || (newlyAdded.isEmpty() && attempts < 6))
            ) {
                val page = pagesOrder[nextPagePointer++]
                attempts++
                getDiscoverCandidatesUseCase(
                    filters = currentFilters(),
                    page = page,
                    omniRatingsMap = reviewRepository.mediaRatingsFlow.value
                ).onSuccess { items ->
                    if (currentToken != sessionToken) return@launch
                    hadSuccess = true
                    val existingPlusNew = state.value.deck + newlyAdded
                    val filtered = filterOutSeenAndLibrary(items, existingPlusNew)
                    newlyAdded.addAll(filtered)
                }.onFailure { err ->
                    lastError = err
                }
            }

            if (currentToken != sessionToken) return@launch

            mutableState.update { state ->
                val combined = (state.deck + newlyAdded).distinctBy { it.mediaKey }
                val shouldSurfaceError = newlyAdded.isEmpty() && !hadSuccess && lastError != null &&
                    state.currentIndex >= combined.size
                state.copy(
                    deck = combined,
                    isLoadingMore = false,
                    hasReachedEnd = nextPagePointer >= pagesOrder.size && (hadSuccess || lastError == null),
                    error = if (shouldSurfaceError) (lastError?.message ?: "Loading error") else state.error
                )
            }

            if (newlyAdded.isNotEmpty()) {
                prefetchDetailsAround(state.value.currentIndex)
            }
        }
    }

    private fun filterOutSeenAndLibrary(
        candidates: List<DiscoverCardItem>,
        alreadyQueued: List<DiscoverCardItem>
    ): List<DiscoverCardItem> {
        val queuedKeys = alreadyQueued.map { it.mediaKey }.toSet()
        val excludeLibrary = state.value.excludeLibraryItems
        return candidates.filter { item ->
            val key = item.mediaKey
            val notSeen = key !in seenMediaKeys && key !in queuedKeys
            val notInLibrary = if (excludeLibrary) {
                key !in libraryMediaKeys
            } else {
                true
            }
            notSeen && notInLibrary
        }
    }

    private fun handleSwipeRight() {
        val currentState = state.value
        val card = currentState.currentCard ?: return
        seenMediaKeys.add(card.mediaKey)

        val updatedLikes = (currentState.likedItems + card).distinctBy { it.mediaKey }
        if (updatedLikes.size >= currentState.targetLikesCount) {
            mutableState.update {
                it.copy(
                    likedItems = updatedLikes,
                    stage = DiscoverStage.MATCHED
                )
            }
            return
        }

        val nextIdx = currentState.currentIndex + 1
        mutableState.update {
            it.copy(
                likedItems = updatedLikes,
                currentIndex = nextIdx
            )
        }
        prefetchDetailsAround(nextIdx)
        if (currentState.deck.size - nextIdx <= 5) {
            loadMoreCandidates()
        }
    }

    private fun handleSwipeLeft() {
        val currentState = state.value
        val card = currentState.currentCard ?: return
        seenMediaKeys.add(card.mediaKey)

        val nextIdx = currentState.currentIndex + 1
        mutableState.update {
            it.copy(currentIndex = nextIdx)
        }
        prefetchDetailsAround(nextIdx)
        if (currentState.deck.size - nextIdx <= 5) {
            loadMoreCandidates()
        }
    }

    private fun cancelPrefetchJobs() {
        prefetchJobs.forEach { it.cancel() }
        prefetchJobs.clear()
    }

    private fun prefetchDetailsAround(startIndex: Int) {
        prefetchJobs.removeAll { !it.isActive }
        val currentDeck = state.value.deck
        for (idx in startIndex..(startIndex + 2)) {
            val card = currentDeck.getOrNull(idx) ?: continue
            if (card.mediaKey in prefetchedDetailKeys) continue
            prefetchedDetailKeys.add(card.mediaKey)

            val job = screenModelScope.launch {
                getMediaDetailUseCase(card.id, card.isMovie).onSuccess { detail ->
                    mutableState.update { state ->
                        val updatedDeck = state.deck.map { item ->
                            if (item.mediaKey == card.mediaKey) {
                                item.copy(
                                    title = detail.title.ifBlank { item.title },
                                    director = detail.director ?: item.director,
                                    runtimeMinutes = detail.runtimeMinutes ?: item.runtimeMinutes,
                                    overview = item.overview.ifBlank { detail.overview }
                                )
                            } else {
                                item
                            }
                        }
                        val updatedLikes = state.likedItems.map { item ->
                            if (item.mediaKey == card.mediaKey) {
                                item.copy(
                                    title = detail.title.ifBlank { item.title },
                                    director = detail.director ?: item.director,
                                    runtimeMinutes = detail.runtimeMinutes ?: item.runtimeMinutes,
                                    overview = item.overview.ifBlank { detail.overview }
                                )
                            } else {
                                item
                            }
                        }
                        state.copy(deck = updatedDeck, likedItems = updatedLikes)
                    }
                }
            }
            prefetchJobs.add(job)
        }
    }

    private fun pickRandomWinner() {
        val likes = state.value.likedItems
        if (likes.isEmpty()) return
        val currentWinner = state.value.highlightedWinnerKey
        val filteredPool = if (likes.size > 1 && currentWinner != null) {
            likes.filter { it.mediaKey != currentWinner }
        } else {
            likes
        }
        val pool = filteredPool.ifEmpty { likes }
        val chosen = pool[Random.nextInt(pool.size)]
        mutableState.update {
            it.copy(
                highlightedWinnerKey = chosen.mediaKey,
                surpriseScrollNonce = it.surpriseScrollNonce + 1
            )
        }
    }

    private fun addToPlanToWatch(item: DiscoverCardItem) {
        val current = state.value
        val itemKey = item.mediaKey
        if (itemKey in current.addedToPlanKeys || itemKey in current.addingToPlanKeys) return

        mutableState.update { it.copy(addingToPlanKeys = it.addingToPlanKeys + itemKey) }
        screenModelScope.launch {
            addMediaToListUseCase(item.toMediaPreview(), LibraryListType.PLAN_TO_WATCH)
                .onSuccess {
                    mutableState.update {
                        it.copy(
                            addingToPlanKeys = it.addingToPlanKeys - itemKey,
                            addedToPlanKeys = it.addedToPlanKeys + itemKey
                        )
                    }
                }
                .onFailure {
                    mutableState.update {
                        it.copy(addingToPlanKeys = it.addingToPlanKeys - itemKey)
                    }
                }
        }
    }

    override fun onDispose() {
        sessionToken++
        loadJob?.cancel()
        loadMoreJob?.cancel()
        cancelPrefetchJobs()
        super.onDispose()
    }
}
