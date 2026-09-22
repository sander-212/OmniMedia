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
    private val allGenres = listOf(
        GenreUiModel(28, Res.string.genre_action, Color(0xFFD32F2F)),       // Глубокий красный
        GenreUiModel(12, Res.string.genre_adventure, Color(0xFFF57C00)),    // Насыщенный оранжевый
        GenreUiModel(16, Res.string.genre_animation, Color(0xFF2E7D32)),    // Изумрудный зеленый
        GenreUiModel(35, Res.string.genre_comedy, Color(0xFFF57F17)),       // Глубокий желто-оранжевый (Amber)
        GenreUiModel(80, Res.string.genre_crime, Color(0xFF1565C0)),        // Насыщенный синий
        GenreUiModel(99, Res.string.genre_documentary, Color(0xFF6A1B9A)),  // Глубокий фиолетовый
        GenreUiModel(18, Res.string.genre_drama, Color(0xFF00838F)),        // Темный циан
        GenreUiModel(10751, Res.string.genre_family, Color(0xFF0277BD)),    // Насыщенный голубой
        GenreUiModel(14, Res.string.genre_fantasy, Color(0xFF4527A0)),      // Темно-фиолетовый (Indigo)
        GenreUiModel(36, Res.string.genre_history, Color(0xFF4E342E)),      // Темно-коричневый
        GenreUiModel(27, Res.string.genre_horror, Color(0xFF37474F)),       // Сине-серый (мрачный)
        GenreUiModel(10402, Res.string.genre_music, Color(0xFFC2185B)),     // Яркий розово-красный (Pink)
        GenreUiModel(9648, Res.string.genre_mystery, Color(0xFF283593)),    // Глубокий индиго
        GenreUiModel(10749, Res.string.genre_romance, Color(0xFFD84315)),   // Темный красно-оранжевый
        GenreUiModel(878, Res.string.genre_scifi, Color(0xFF00695C)),       // Темный Teal
        GenreUiModel(53, Res.string.genre_thriller, Color(0xFF424242)),     // Темно-серый
        GenreUiModel(10752, Res.string.genre_war, Color(0xFF558B2F)),       // Оливковый
        GenreUiModel(37, Res.string.genre_western, Color(0xFF6D4C41)),      // Коричневый
        GenreUiModel(10762, Res.string.genre_kids, Color(0xFFE91E63)),      // Яркий розовый
        GenreUiModel(10764, Res.string.genre_reality, Color(0xFF9C27B0)),   // Классический фиолетовый
        GenreUiModel(10767, Res.string.genre_talk, Color(0xFF009688))       // Классический Teal
    )

    init {
        loadData()
    }

    private fun loadData() {
        val randomSelection = allGenres.shuffled().take(6)
        mutableState.update {
            it.copy(
                isLoading = true,
                error = null,
                randomGenres = randomSelection,
                allGenres = allGenres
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
                performSearch(event.query, state.value.selectedCategoryIndex)
            }
            is SearchEvent.OnCategorySelected -> {
                mutableState.update { it.copy(selectedCategoryIndex = event.index) }
                applyFiltersAndSearch()
            }
            SearchEvent.OnRetry -> loadData()

            is SearchEvent.SetFilterSheetVisibility -> mutableState.update {
                it.copy(isFilterSheetVisible = event.isVisible)
            }
            is SearchEvent.ToggleGenreFilter -> {
                mutableState.update { state ->
                    val current = state.filters.selectedGenres.toMutableSet()
                    if (current.contains(event.genreId)) current.remove(event.genreId) else current.add(event.genreId)
                    state.copy(filters = state.filters.copy(selectedGenres = current))
                }
                applyFiltersAndSearch()
            }

            is SearchEvent.SetDecadeFilter -> {
                mutableState.update {
                    it.copy(filters = it.filters.copy(selectedDecade = event.decade, exactYear = ""))
                }
                applyFiltersAndSearch()
            }

            is SearchEvent.SetExactYearFilter -> {
                mutableState.update {
                    it.copy(filters = it.filters.copy(exactYear = event.year, selectedDecade = null))
                }
                applyFiltersAndSearch()
            }

            is SearchEvent.SetCertificationFilter -> {
                mutableState.update {
                    it.copy(filters = it.filters.copy(selectedCertification = event.cert))
                }
                applyFiltersAndSearch()
            }

            is SearchEvent.ResetFilters -> {
                mutableState.update {
                    it.copy(filters = SearchFilterState())
                }
                applyFiltersAndSearch()
            }

            is SearchEvent.ApplyFilters -> {
                mutableState.update { it.copy(isFilterSheetVisible = false) }
                applyFiltersAndSearch()
            }

            is SearchEvent.LoadNextPage -> {
                applyFiltersAndSearch(isLoadMore = true)
            }
        }
    }

    private fun applyFiltersAndSearch(isLoadMore: Boolean = false) {
        val hasFilters = state.value.filters.selectedGenres.isNotEmpty() ||
                state.value.filters.selectedDecade != null ||
                state.value.filters.exactYear.isNotEmpty() ||
                state.value.filters.selectedCertification != null

        if (state.value.query.isNotBlank() || hasFilters) {
            performSearch(state.value.query, state.value.selectedCategoryIndex, isLoadMore)
        } else {
            mutableState.update {
                it.copy(searchResults = emptyList(), isSearching = false, currentPage = 1, canLoadMore = true)
            }
        }
    }
    private fun performSearch(query: String, categoryIndex: Int, isLoadMore: Boolean = false) {
        if (!isLoadMore) {
            searchJob?.cancel()
        } else if (state.value.isPaginating || !state.value.canLoadMore) {
            return
        }

        val currentFilters = state.value.filters
        val domainFilters = SearchFilters(
            genres = currentFilters.selectedGenres,
            decade = currentFilters.selectedDecade,
            exactYear = currentFilters.exactYear,
            certification = currentFilters.selectedCertification
        )

        searchJob = screenModelScope.launch {
            val pageToLoad = if (isLoadMore) state.value.currentPage + 1 else 1

            if (isLoadMore) {
                mutableState.update { it.copy(isPaginating = true) }
            } else {
                mutableState.update { it.copy(isSearching = true, searchResults = emptyList(), canLoadMore = true, currentPage = 1) }
                delay(500)
            }

            searchMediaUseCase(query, categoryIndex, domainFilters, pageToLoad).fold(
                onSuccess = { newItems ->
                    mutableState.update { currentState ->
                        if (isLoadMore) {
                            currentState.copy(
                                searchResults = currentState.searchResults + newItems,
                                currentPage = pageToLoad,
                                isPaginating = false,
                                canLoadMore = newItems.isNotEmpty()
                            )
                        } else {
                            currentState.copy(
                                searchResults = newItems,
                                currentPage = 1,
                                isSearching = false,
                                canLoadMore = newItems.isNotEmpty()
                            )
                        }
                    }
                },
                onFailure = {
                    mutableState.update { it.copy(isSearching = false, isPaginating = false) }
                }
            )
        }
    }
}