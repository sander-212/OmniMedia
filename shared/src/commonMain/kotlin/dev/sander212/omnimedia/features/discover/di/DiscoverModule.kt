package dev.sander212.omnimedia.features.discover.di

import dev.sander212.omnimedia.features.discover.domain.usecase.GetDiscoverCandidatesUseCase
import dev.sander212.omnimedia.features.discover.presentation.DiscoverScreenModel
import org.koin.dsl.module

val discoverModule = module {
    factory { GetDiscoverCandidatesUseCase(get()) }
    factory { DiscoverScreenModel(get(), get(), get(), get(), get(), get()) }
}
