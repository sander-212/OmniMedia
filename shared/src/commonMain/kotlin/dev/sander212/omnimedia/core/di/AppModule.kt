package dev.sander212.omnimedia.core.di

import dev.sander212.omnimedia.core.network.createTmdbHttpClient
import org.koin.dsl.module

val appModule = module {
    single { createTmdbHttpClient() }

}