package dev.sander212.omnimedia.features.review.di

import dev.sander212.omnimedia.features.review.data.repository.ReviewRepositoryImpl
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.review.domain.usecase.GetMediaReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.GetUserReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.RemoveUserReviewUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.SubmitReviewUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.ToggleReviewLikeUseCase
import dev.sander212.omnimedia.features.review.presentation.WriteReviewScreenModel
import org.koin.dsl.module

val reviewModule = module {
    single<ReviewRepository> { ReviewRepositoryImpl(get()) }
    factory { SubmitReviewUseCase(get()) }
    factory { RemoveUserReviewUseCase(get()) }
    factory { ToggleReviewLikeUseCase(get()) }
    factory { GetMediaReviewsUseCase(get()) }
    factory { GetUserReviewsUseCase(get()) }
    factory { WriteReviewScreenModel(get(), get()) }
}
