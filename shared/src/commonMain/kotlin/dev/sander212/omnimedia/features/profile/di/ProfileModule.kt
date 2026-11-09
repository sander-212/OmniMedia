package dev.sander212.omnimedia.features.profile.di

import dev.sander212.omnimedia.features.profile.presentation.ProfileScreenModel
import dev.sander212.omnimedia.features.profile.presentation.UserProfileScreenModel
import org.koin.dsl.module

val profileModule = module {
    factory { ProfileScreenModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
    factory { UserProfileScreenModel(get(), get(), get(), get(), get(), get(), get(), get(), get(), get()) }
}
