package dev.sander212.omnimedia.features.user.di

import dev.sander212.omnimedia.features.user.data.repository.UserRepositoryImpl
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import dev.sander212.omnimedia.features.user.domain.usecase.GetUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UpdateUserProfileUseCase
import dev.sander212.omnimedia.features.user.domain.usecase.UploadAvatarUseCase
import org.koin.dsl.module

val userModule = module {
    single<UserRepository> { UserRepositoryImpl() }
    factory { UpdateUserProfileUseCase(get()) }
    factory { UploadAvatarUseCase(get()) }
    factory { GetUserProfileUseCase(get()) }
}