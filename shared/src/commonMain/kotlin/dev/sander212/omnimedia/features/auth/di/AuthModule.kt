package dev.sander212.omnimedia.features.auth.di

import dev.sander212.omnimedia.features.auth.data.repository.AuthRepositoryImpl
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.auth.domain.usecase.ChangePasswordUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.CheckEmailVerificationUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.DeleteAccountUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.GoogleSignInUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SendPasswordResetEmailUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SignInUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SignOutUseCase
import dev.sander212.omnimedia.features.auth.domain.usecase.SignUpUseCase
import dev.sander212.omnimedia.features.auth.presentation.forgot_password.ForgotPasswordScreenModel
import dev.sander212.omnimedia.features.auth.presentation.login.EmailSignInScreenModel
import dev.sander212.omnimedia.features.auth.presentation.signup.SignUpScreenModel
import dev.sander212.omnimedia.features.auth.presentation.verification.EmailVerificationScreenModel
import dev.sander212.omnimedia.features.auth.presentation.welcome.WelcomeScreenModel
import dev.sander212.omnimedia.features.user.data.repository.UserRepositoryImpl
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import org.koin.dsl.module

val authModule = module {
    single<AuthRepository> { AuthRepositoryImpl() }
    single<UserRepository> { UserRepositoryImpl() }

    factory { SignUpUseCase(get(), get()) }
    factory { CheckEmailVerificationUseCase(get()) }
    factory { SignInUseCase(get()) }
    factory { SignOutUseCase(get()) }
    factory { ChangePasswordUseCase(get()) }
    factory { DeleteAccountUseCase(get(), get(), get(), get()) }

    factory { EmailSignInScreenModel(get()) }
    factory { SignUpScreenModel(get()) }
    factory { EmailVerificationScreenModel(get(), get()) }

    factory { SendPasswordResetEmailUseCase(get()) }
    factory { ForgotPasswordScreenModel(get()) }

    factory { GoogleSignInUseCase(get(), get()) }
    factory { WelcomeScreenModel(get()) }
}
