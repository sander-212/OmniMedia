package dev.sander212.omnimedia.features.importer.di

import dev.sander212.omnimedia.core.network.createPlatformHttpClient
import dev.sander212.omnimedia.features.importer.data.remote.AniListApiClient
import dev.sander212.omnimedia.features.importer.data.remote.LetterboxdRssClient
import dev.sander212.omnimedia.features.importer.data.remote.MalListApiClient
import dev.sander212.omnimedia.features.importer.data.remote.ShikimoriApiClient
import dev.sander212.omnimedia.features.importer.data.repository.ImportRepositoryImpl
import dev.sander212.omnimedia.features.importer.domain.repository.ImportRepository
import dev.sander212.omnimedia.features.importer.domain.usecase.CommitImportUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchAniListByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchLetterboxdByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchMyAnimeListByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchShikimoriByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.ParseImportFileUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.ParsePastedListUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.ResolveImportEntriesUseCase
import dev.sander212.omnimedia.features.importer.presentation.ImportScreenModel
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json
import org.koin.core.qualifier.named
import org.koin.dsl.module

private const val EXTERNAL_IMPORT_HTTP_CLIENT = "ExternalImportHttpClient"

val importModule = module {
    single(named(EXTERNAL_IMPORT_HTTP_CLIENT)) {
        createPlatformHttpClient {
            install(HttpTimeout) {
                connectTimeoutMillis = 15_000
                socketTimeoutMillis = 25_000
                requestTimeoutMillis = 30_000
            }
            install(UserAgent) {
                agent = "OmniMedia/1.0 (KMP Library Importer)"
            }
            install(ContentNegotiation) {
                json(
                    Json {
                        ignoreUnknownKeys = true
                        isLenient = true
                        explicitNulls = false
                    }
                )
            }
        }
    }

    single { AniListApiClient(get(named(EXTERNAL_IMPORT_HTTP_CLIENT))) }
    single { LetterboxdRssClient(get(named(EXTERNAL_IMPORT_HTTP_CLIENT))) }
    single { ShikimoriApiClient(get(named(EXTERNAL_IMPORT_HTTP_CLIENT))) }
    single { MalListApiClient(get(named(EXTERNAL_IMPORT_HTTP_CLIENT))) }

    single<ImportRepository> {
        ImportRepositoryImpl(
            tmdbHttpClient = get(),
            aniListApiClient = get(),
            letterboxdRssClient = get(),
            shikimoriApiClient = get(),
            malListApiClient = get(),
            libraryRepository = get(),
            reviewRepository = get()
        )
    }

    factory { FetchAniListByUsernameUseCase(get()) }
    factory { FetchLetterboxdByUsernameUseCase(get()) }
    factory { FetchShikimoriByUsernameUseCase(get()) }
    factory { FetchMyAnimeListByUsernameUseCase(get()) }
    factory { ParseImportFileUseCase(get()) }
    factory { ParsePastedListUseCase(get()) }
    factory { ResolveImportEntriesUseCase(get()) }
    factory { CommitImportUseCase(get()) }

    factory {
        ImportScreenModel(
            fetchAniListByUsernameUseCase = get(),
            fetchLetterboxdByUsernameUseCase = get(),
            fetchShikimoriByUsernameUseCase = get(),
            fetchMyAnimeListByUsernameUseCase = get(),
            parseImportFileUseCase = get(),
            parsePastedListUseCase = get(),
            resolveImportEntriesUseCase = get(),
            commitImportUseCase = get()
        )
    }
}
