package dev.sander212.omnimedia.features.home.di

import dev.sander212.omnimedia.features.home.presentation.HomeScreenModel
import org.koin.dsl.module

val homeModule = module {
    factory { HomeScreenModel(get(), get()) }
}