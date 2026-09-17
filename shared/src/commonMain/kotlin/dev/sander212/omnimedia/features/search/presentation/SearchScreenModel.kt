package dev.sander212.omnimedia.features.search.presentation

import androidx.compose.ui.graphics.Color
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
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
        GenreUiModel(28, Res.string.genre_action, Color(0xFFE53935)), // Червоний
        GenreUiModel(12, Res.string.genre_adventure, Color(0xFFFB8C00)), // Помаранчевий
        GenreUiModel(16, Res.string.genre_animation, Color(0xFF43A047)), // Зелений
        GenreUiModel(35, Res.string.genre_comedy, Color(0xFFFFB300)), // Жовтий
        GenreUiModel(80, Res.string.genre_crime, Color(0xFF3949AB)), // Синій
        GenreUiModel(99, Res.string.genre_documentary, Color(0xFF8E24AA)), // Фіолетовий
        GenreUiModel(18, Res.string.genre_drama, Color(0xFF00ACC1)), // Бірюзовий
        GenreUiModel(10751, Res.string.genre_family, Color(0xFF039BE5)), // Блакитний
        GenreUiModel(14, Res.string.genre_fantasy, Color(0xFF5E35B1)), // Темно-фіолетовий
        GenreUiModel(36, Res.string.genre_history, Color(0xFF6D4C41)), // Коричневий
        GenreUiModel(27, Res.string.genre_horror, Color(0xFF212121)), // Майже чорний
        GenreUiModel(10402, Res.string.genre_music, Color(0xFFD81B60)), // Рожевий
        GenreUiModel(9648, Res.string.genre_mystery, Color(0xFF1E88E5)), // Темно-синій
        GenreUiModel(10749, Res.string.genre_romance, Color(0xFFE91E63)), // Яскраво-рожевий
        GenreUiModel(878, Res.string.genre_scifi, Color(0xFF00897B)), // Смарагдовий
        GenreUiModel(53, Res.string.genre_thriller, Color(0xFF455A64)), // Сіро-синій
        GenreUiModel(10752, Res.string.genre_war, Color(0xFF5D4037)), // Темно-коричневий
        GenreUiModel(37, Res.string.genre_western, Color(0xFF8D6E63)) // Світло-коричневий
    )

    init {
        loadData()
    }

    private fun loadData() {
        val randomSelection = allGenres.shuffled().take(6)
        mutableState.update { it.copy(isLoading = true, error = null, randomGenres = randomSelection) }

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
                if (state.value.query.isNotBlank()) {
                    performSearch(state.value.query, event.index)
                }
            }
            SearchEvent.OnRetry -> loadData()
        }
    }
    private fun performSearch(query: String, categoryIndex: Int) {
        searchJob?.cancel()

        if (query.isBlank()) {
            mutableState.update { it.copy(searchResults = emptyList(), isSearching = false) }
            return
        }

        searchJob = screenModelScope.launch {
            mutableState.update { it.copy(isSearching = true) }

            delay(500)

            searchMediaUseCase(query, categoryIndex).fold(
                onSuccess = { items ->
                    mutableState.update { it.copy(searchResults = items, isSearching = false) }
                },
                onFailure = {
                    mutableState.update { it.copy(searchResults = emptyList(), isSearching = false) }
                }
            )
        }
    }
}