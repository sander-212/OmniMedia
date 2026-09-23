package dev.sander212.omnimedia.features.library.di

import dev.sander212.omnimedia.features.library.presentation.LibraryScreenModel
import org.koin.dsl.module

val LibraryModule = module {
    factory { LibraryScreenModel() }
}