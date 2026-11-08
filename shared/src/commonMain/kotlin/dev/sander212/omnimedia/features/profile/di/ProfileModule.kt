package dev.sander212.omnimedia.features.profile.di

import dev.sander212.omnimedia.features.profile.presentation.ProfileScreenModel
import org.koin.dsl.module

val profileModule = module {
    factory { ProfileScreenModel(get(), get(), get(), get(), get(), get(), get(), get(), get()) }
}
