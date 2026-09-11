package dev.sander212.omnimedia.features.auth.di

import dev.sander212.omnimedia.features.auth.presentation.login.EmailSignInScreenModel
import dev.sander212.omnimedia.features.auth.presentation.signup.SignUpScreenModel
import org.koin.dsl.module

val authModule = module {
    factory { EmailSignInScreenModel() }
    factory { SignUpScreenModel() }
}