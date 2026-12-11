package dev.sander212.omnimedia.features.library.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.library.domain.model.LibraryItem
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.components.matchesLibraryQuery
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class LibraryScreenModel(
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase
) : StateScreenModel<LibraryState>(LibraryState()) {

    private var allLibraryItems: List<LibraryItem> = emptyList()
    private var loadJob: Job? = null
    private var currentUserId: String? = null
    private var hasInitializedUser: Boolean = false

    fun refreshForCurrentUser() {
        val resolvedUid = Firebase.auth.currentUser?.uid
        if (!hasInitializedUser || currentUserId != resolvedUid || loadJob == null || loadJob?.isActive != true) {
            hasInitializedUser = true
            currentUserId = resolvedUid
            observeLibrary(userId = resolvedUid)
        } else {
            updateCountsForCurrentTab()
        }
    }

    fun loadForUser(userId: String?, initialCategoryIndex: Int = 0) {
        val resolvedUid = userId ?: Firebase.auth.currentUser?.uid
        val isSwitchingUser = !hasInitializedUser || currentUserId != resolvedUid
        if (isSwitchingUser) {
            mutableState.update { it.copy(selectedCategoryIndex = initialCategoryIndex, searchQuery = "") }
        }
        if (isSwitchingUser || loadJob == null || loadJob?.isActive != true) {
            hasInitializedUser = true
            currentUserId = resolvedUid
            observeLibrary(userId = resolvedUid)
        } else {
            updateCountsForCurrentTab()
        }
    }

    private fun observeLibrary(userId: String?) {
        loadJob?.cancel()
        allLibraryItems = emptyList()
        mutableState.update {
            it.copy(
                isLoading = true,
                favoritesCount = 0,
                planToWatchCount = 0,
                watchedCount = 0,
                droppedCount = 0,
                searchResults = emptyList()
            )
        }
        loadJob = screenModelScope.launch {
            getLibraryItemsUseCase(userId).collectLatest { items ->
                allLibraryItems = items
                updateCountsForCurrentTab()
            }
        }
    }

    fun onEvent(event: LibraryEvent) {
        when (event) {
            is LibraryEvent.OnCategorySelected -> {
                mutableState.update { it.copy(selectedCategoryIndex = event.index) }
                updateCountsForCurrentTab()
            }
            is LibraryEvent.OnSearchQueryChanged -> {
                mutableState.update { it.copy(searchQuery = event.query) }
                updateCountsForCurrentTab()
            }
        }
    }

    private fun updateCountsForCurrentTab() {
        val currentMediaType = when (state.value.selectedCategoryIndex) {
            0 -> MediaType.MOVIE.name
            1 -> MediaType.SERIAL.name
            2 -> MediaType.ANIME.name
            else -> MediaType.MOVIE.name
        }

        val filteredItems = allLibraryItems.filter { it.mediaType == currentMediaType }
        val query = state.value.searchQuery
        val matchedResults = if (query.isBlank()) {
            emptyList()
        } else {
            filteredItems
                .filter { matchesLibraryQuery(it.title, query) }
                .sortedByDescending { it.addedAt }
                .map { item ->
                    val parsedMediaType = runCatching { MediaType.valueOf(item.mediaType) }
                        .getOrDefault(MediaType.MOVIE)
                    LibrarySearchResultItem(
                        preview = MediaPreview(
                            id = item.mediaId,
                            title = item.title,
                            posterUrl = item.posterUrl,
                            rating = item.rating,
                            isMovie = item.isMovie ?: (parsedMediaType == MediaType.MOVIE),
                            mediaType = parsedMediaType
                        ),
                        listType = item.listType
                    )
                }
        }

        mutableState.update { currentState ->
            currentState.copy(
                isLoading = false,
                favoritesCount = filteredItems.count { it.listType == LibraryListType.FAVORITES },
                planToWatchCount = filteredItems.count { it.listType == LibraryListType.PLAN_TO_WATCH },
                watchedCount = filteredItems.count { it.listType == LibraryListType.WATCHED },
                droppedCount = filteredItems.count { it.listType == LibraryListType.DROPPED },
                searchResults = matchedResults
            )
        }
    }
}
