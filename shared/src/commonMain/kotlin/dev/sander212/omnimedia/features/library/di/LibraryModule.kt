package dev.sander212.omnimedia.features.library.di

import dev.sander212.omnimedia.features.library.data.repository.LibraryRepositoryImpl
import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.library.domain.usecase.AddMediaToListUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.CheckMediaListStatusUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.RemoveMediaFromListUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryScreenModel
import dev.sander212.omnimedia.features.library.presentation.list.LibraryListDetailsScreenModel
import org.koin.dsl.module

val LibraryModule = module {
    single<LibraryRepository> { LibraryRepositoryImpl() }

    factory { AddMediaToListUseCase(get()) }
    factory { LibraryScreenModel(get()) }
    factory { CheckMediaListStatusUseCase(get()) }
    factory { GetLibraryItemsUseCase(get()) }
    factory { LibraryListDetailsScreenModel(get()) }
    factory { RemoveMediaFromListUseCase(get()) }
}