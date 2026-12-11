package dev.sander212.omnimedia.features.media.di

import dev.sander212.omnimedia.features.media.data.repository.MediaRepositoryImpl
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
import dev.sander212.omnimedia.features.media.domain.usecase.GetActorDetailUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetHomeMediaUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaByGenreUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaDetailUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaListUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.GetTrendingAllUseCase
import dev.sander212.omnimedia.features.media.domain.usecase.SearchMediaUseCase
import dev.sander212.omnimedia.features.media.presentation.actor.ActorDetailScreenModel
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreenModel
import dev.sander212.omnimedia.features.media.presentation.list.MediaListScreenModel
import org.koin.dsl.module

val mediaModule = module {
    single<MediaRepository> { MediaRepositoryImpl(get()) }
    factory { GetHomeMediaUseCase(get()) }
    factory { GetMediaDetailUseCase(get()) }
    factory { GetActorDetailUseCase(get()) }
    factory { MediaDetailScreenModel(get(), get(), get(), get(), get(), get(), get(), get()) }
    factory { ActorDetailScreenModel(get()) }
    factory { GetMediaListUseCase(get()) }
    factory { MediaListScreenModel(get(), get()) }
    factory { GetTrendingAllUseCase(get()) }
    factory { GetMediaByGenreUseCase(get()) }
    factory { SearchMediaUseCase(get()) }
}
