package dev.sander212.omnimedia.features.search.presentation

import androidx.compose.ui.graphics.Color
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.media.domain.model.SearchFilters
import dev.sander212.omnimedia.features.media.domain.usecase.GetTrendingAllUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.SearchMediaUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

class SearchScreenModel(
    private val getTrendingAllUseCase: GetTrendingAllUseCase,
    private val searchMediaUseCase: SearchMediaUseCase
) : StateScreenModel<SearchState>(SearchState()) {

    private var searchJob: Job? = null
    private var searchRequestId: Long = 0L
    private var filtersAtSheetOpen: SearchFilterState? = null

    private val masterGenres = listOf(
        GenreUiModel(28, Res.string.genre_action, Color(0xFFD32F2F)),       // Бойовик
        GenreUiModel(12, Res.string.genre_adventure, Color(0xFFF57C00)),    // Пригоди
        GenreUiModel(16, Res.string.genre_animation, Color(0xFF2E7D32)),    // Анімація
        GenreUiModel(35, Res.string.genre_comedy, Color(0xFFF57F17)),       // Комедія
        GenreUiModel(80, Res.string.genre_crime, Color(0xFF1565C0)),        // Кримінал
        GenreUiModel(99, Res.string.genre_documentary, Color(0xFF6A1B9A)),  // Документальний
        GenreUiModel(18, Res.string.genre_drama, Color(0xFF00838F)),        // Драма
        GenreUiModel(10751, Res.string.genre_family, Color(0xFF0277BD)),    // Сімейний
        GenreUiModel(14, Res.string.genre_fantasy, Color(0xFF4527A0)),      // Фентезі
        GenreUiModel(36, Res.string.genre_history, Color(0xFF4E342E)),      // Історія
        GenreUiModel(27, Res.string.genre_horror, Color(0xFF37474F)),       // Жахи
        GenreUiModel(10402, Res.string.genre_music, Color(0xFFC2185B)),     // Музика
        GenreUiModel(9648, Res.string.genre_mystery, Color(0xFF283593)),    // Детектив
        GenreUiModel(10749, Res.string.genre_romance, Color(0xFFD84315)),   // Мелодрама
        GenreUiModel(878, Res.string.genre_scifi, Color(0xFF00695C)),       // Фантастика
        GenreUiModel(53, Res.string.genre_thriller, Color(0xFF424242)),     // Трилер
        GenreUiModel(10752, Res.string.genre_war, Color(0xFF558B2F)),       // Військовий
        GenreUiModel(37, Res.string.genre_western, Color(0xFF6D4C41)),      // Вестерн
        GenreUiModel(10762, Res.string.genre_kids, Color(0xFFE91E63)),      // Дитячий
        GenreUiModel(10764, Res.string.genre_reality, Color(0xFF9C27B0)),   // Реаліті
        GenreUiModel(10767, Res.string.genre_talk, Color(0xFF009688))       // Ток-шоу
    )

    // Жанри, яких не буває в Аніме (Документальний, Вестерн, Реаліті, Ток-шоу)
    private val animeExcludedGenreIds = setOf(16, 99, 37, 10764, 10767)

    // Жанри, яких не буває в повнометражних Фільмах (Реаліті, Ток-шоу)
    private val movieExcludedGenreIds = setOf(10764, 10767)

    private fun getGenresForCategory(categoryIndex: Int): List<GenreUiModel> {
        return when (categoryIndex) {
            1 -> masterGenres.filterNot { it.id in movieExcludedGenreIds }
            3 -> masterGenres.filterNot { it.id in animeExcludedGenreIds }
            else -> masterGenres
        }
    }

    init {
        loadData()
    }

    private fun loadData() {
        val randomSelection = masterGenres
            .filterNot { it.id in setOf(10764, 10767) }
            .shuffled()
            .take(6)

        mutableState.update {
            it.copy(
                isLoading = true,
                error = null,
                randomGenres = randomSelection,
                allGenres = getGenresForCategory(it.selectedCategoryIndex)
            )
        }

        screenModelScope.launch {
            getTrendingAllUseCase().fold(
                onSuccess = { items ->
                    mutableState.update { it.copy(isLoading = false, trendingItems = items) }
                },
                onFailure = { err ->
                    mutableState.update { it.copy(isLoading = false, error = err.message) }
                }
            )
        }
    }

    fun onEvent(event: SearchEvent) {
        when (event) {
            is SearchEvent.OnQueryChanged -> {
                mutableState.update { it.copy(query = event.query) }
                applyFiltersAndSearch(debounce = true)
            }
            is SearchEvent.OnCategorySelected -> {
                val allowedGenres = getGenresForCategory(event.index)
                val allowedIds = allowedGenres.map { it.id }.toSet()
                mutableState.update { state ->
                    state.copy(
                        selectedCategoryIndex = event.index,
                        allGenres = allowedGenres,
                        filters = state.filters.copy(
                            selectedGenres = state.filters.selectedGenres.intersect(allowedIds)
                        )
                    )
                }
                applyFiltersAndSearch()
            }
            SearchEvent.OnRetry -> {
                if (state.value.searchError != null) {
                    applyFiltersAndSearch()
                } else {
                    loadData()
                }
            }

            is SearchEvent.SetFilterSheetVisibility -> {
                if (event.isVisible) {
                    filtersAtSheetOpen = state.value.filters
                    mutableState.update { it.copy(isFilterSheetVisible = true) }
                } else {
                    val previousFilters = filtersAtSheetOpen
                    filtersAtSheetOpen = null
                    val changed = previousFilters != null && previousFilters != state.value.filters
                    mutableState.update { it.copy(isFilterSheetVisible = false) }
                    if (changed) {
                        applyFiltersAndSearch()
                    }
                }
            }
            is SearchEvent.ToggleGenreFilter -> {
                mutableState.update { state ->
                    val current = state.filters.selectedGenres.toMutableSet()
                    if (current.contains(event.genreId)) current.remove(event.genreId) else current.add(event.genreId)
                    state.copy(filters = state.filters.copy(selectedGenres = current))
                }
                if (!state.value.isFilterSheetVisible) {
                    applyFiltersAndSearch()
                }
            }

            is SearchEvent.ToggleDecadeFilter -> {
                mutableState.update { state ->
                    val current = state.filters.selectedDecades.toMutableSet()
                    if (current.contains(event.decade)) current.remove(event.decade) else current.add(event.decade)
                    state.copy(filters = state.filters.copy(selectedDecades = current, exactYear = ""))
                }
                if (!state.value.isFilterSheetVisible) {
                    applyFiltersAndSearch()
                }
            }

            is SearchEvent.SetExactYearFilter -> {
                mutableState.update {
                    it.copy(filters = it.filters.copy(exactYear = event.year, selectedDecades = emptySet()))
                }
                if (!state.value.isFilterSheetVisible) {
                    applyFiltersAndSearch(debounce = true)
                }
            }

            is SearchEvent.SetCertificationFilter -> {
                mutableState.update {
                    it.copy(filters = it.filters.copy(selectedCertification = event.cert))
                }
                if (!state.value.isFilterSheetVisible) {
                    applyFiltersAndSearch()
                }
            }

            is SearchEvent.ResetFilters -> {
                mutableState.update {
                    it.copy(filters = SearchFilterState())
                }
                if (!state.value.isFilterSheetVisible) {
                    applyFiltersAndSearch()
                }
            }

            is SearchEvent.ApplyFilters -> {
                filtersAtSheetOpen = null
                mutableState.update { it.copy(isFilterSheetVisible = false) }
                applyFiltersAndSearch()
            }

            is SearchEvent.LoadNextPage -> {
                applyFiltersAndSearch(isLoadMore = true)
            }
        }
    }

    private fun applyFiltersAndSearch(isLoadMore: Boolean = false, debounce: Boolean = false) {
        val currentState = state.value
        val validExactYear = currentState.filters.exactYear.takeIf { it.length == 4 }.orEmpty()
        val effectiveFilters = currentState.filters.copy(exactYear = validExactYear)
        mutableState.update { it.copy(appliedFilters = effectiveFilters) }

        val hasFilters = effectiveFilters.selectedGenres.isNotEmpty() ||
                effectiveFilters.selectedDecades.isNotEmpty() ||
                effectiveFilters.exactYear.isNotEmpty() ||
                effectiveFilters.selectedCertification != null

        if (currentState.query.isNotBlank() || hasFilters || currentState.selectedCategoryIndex != 0) {
            performSearch(
                query = currentState.query,
                categoryIndex = currentState.selectedCategoryIndex,
                appliedFilters = effectiveFilters,
                isLoadMore = isLoadMore,
                debounce = debounce
            )
        } else {
            searchRequestId++
            searchJob?.cancel()
            mutableState.update {
                it.copy(
                    searchResults = emptyList(),
                    isSearching = false,
                    isPaginating = false,
                    searchError = null,
                    currentPage = 1,
                    canLoadMore = true
                )
            }
        }
    }

    private fun performSearch(
        query: String,
        categoryIndex: Int,
        appliedFilters: SearchFilterState,
        isLoadMore: Boolean = false,
        debounce: Boolean = false
    ) {
        if (!isLoadMore) {
            searchJob?.cancel()
        } else if (state.value.isPaginating || !state.value.canLoadMore) {
            return
        }

        val requestId = ++searchRequestId
        val domainFilters = SearchFilters(
            genres = appliedFilters.selectedGenres,
            decades = appliedFilters.selectedDecades,
            exactYear = appliedFilters.exactYear,
            certification = appliedFilters.selectedCertification
        )

        searchJob = screenModelScope.launch {
            val pageToLoad = if (isLoadMore) state.value.currentPage + 1 else 1

            if (isLoadMore) {
                mutableState.update { it.copy(isPaginating = true, searchError = null) }
            } else {
                mutableState.update {
                    it.copy(
                        isSearching = true,
                        isPaginating = false,
                        searchError = null,
                        searchResults = emptyList(),
                        canLoadMore = true,
                        currentPage = 1
                    )
                }
                if (debounce) {
                    delay(300)
                }
            }

            searchMediaUseCase(query, categoryIndex, domainFilters, pageToLoad).fold(
                onSuccess = { newItems ->
                    if (requestId != searchRequestId) return@fold
                    mutableState.update { currentState ->
                        if (isLoadMore) {
                            currentState.copy(
                                searchResults = (currentState.searchResults + newItems).distinctBy { it.canonicalKey },
                                currentPage = pageToLoad,
                                isPaginating = false,
                                searchError = null,
                                canLoadMore = newItems.isNotEmpty()
                            )
                        } else {
                            currentState.copy(
                                searchResults = newItems.distinctBy { it.canonicalKey },
                                currentPage = 1,
                                isSearching = false,
                                isPaginating = false,
                                searchError = null,
                                canLoadMore = newItems.isNotEmpty()
                            )
                        }
                    }
                },
                onFailure = { err ->
                    if (requestId != searchRequestId) return@fold
                    mutableState.update {
                        it.copy(
                            isSearching = false,
                            isPaginating = false,
                            searchError = err.message ?: "error"
                        )
                    }
                }
            )
        }
    }
}
