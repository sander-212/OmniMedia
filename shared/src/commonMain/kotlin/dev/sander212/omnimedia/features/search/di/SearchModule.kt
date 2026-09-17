package dev.sander212.omnimedia.features.search.di

import dev.sander212.omnimedia.features.search.presentation.SearchScreenModel
import org.koin.dsl.module

val searchModule = module {
    factory { SearchScreenModel(get(), get()) }
}