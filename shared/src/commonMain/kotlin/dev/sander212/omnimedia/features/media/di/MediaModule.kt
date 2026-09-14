package dev.sander212.omnimedia.features.media.di

import dev.sander212.omnimedia.features.media.data.repository.MediaRepositoryImpl
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
import dev.sander212.omnimedia.features.media.domain.usecase.GetHomeMediaUseCase
import org.koin.dsl.module

val mediaModule = module {
    single<MediaRepository> { MediaRepositoryImpl(get()) }
    factory { GetHomeMediaUseCase(get()) }
}