package dev.sander212.omnimedia.features.library.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import kotlinx.coroutines.flow.update

class LibraryScreenModel : StateScreenModel<LibraryState>(LibraryState()) {

    fun onEvent(event: LibraryEvent) {
        when (event) {
            is LibraryEvent.OnCategorySelected -> {
                mutableState.update { it.copy(selectedCategoryIndex = event.index) }
                // TODO: У майбутньому тут буде завантаження даних для вибраної категорії (Фільми/Серіали/Аніме)
            }
            is LibraryEvent.OnListClicked -> {
                // TODO: Навігація на екран конкретного списку (наприклад, FavoritesScreen)
                println("Clicked on list: ${event.listType}")
            }
        }
    }
}