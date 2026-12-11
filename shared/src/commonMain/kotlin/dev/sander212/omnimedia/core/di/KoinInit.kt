package dev.sander212.omnimedia.core.di

import dev.sander212.omnimedia.features.auth.di.authModule
import dev.sander212.omnimedia.features.friends.di.friendsModule
import dev.sander212.omnimedia.features.library.di.libraryModule
import dev.sander212.omnimedia.features.review.di.reviewModule
import dev.sander212.omnimedia.features.user.di.userModule
import org.koin.core.context.startKoin
import org.koin.dsl.KoinAppDeclaration

fun initKoin(appDeclaration: KoinAppDeclaration = {}) {
    startKoin {
        appDeclaration()
        modules(appModule, authModule, userModule, friendsModule, reviewModule, libraryModule)
    }
}