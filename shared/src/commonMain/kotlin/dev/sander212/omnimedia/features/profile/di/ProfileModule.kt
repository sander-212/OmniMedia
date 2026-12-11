package dev.sander212.omnimedia.features.profile.di

import dev.sander212.omnimedia.features.profile.presentation.ProfileScreenModel
import dev.sander212.omnimedia.features.profile.presentation.SettingsScreenModel
import dev.sander212.omnimedia.features.profile.presentation.UserProfileScreenModel
import org.koin.dsl.module

val profileModule = module {
    factory {
        ProfileScreenModel(
            observeUserProfileUseCase = get(),
            getCachedUserProfileUseCase = get(),
            getLibraryItemsUseCase = get(),
            getUserReviewsUseCase = get(),
            removeUserReviewUseCase = get(),
            observeFriendsUseCase = get(),
            reviewRepository = get()
        )
    }
    factory {
        SettingsScreenModel(
            observeUserProfileUseCase = get(),
            getCachedUserProfileUseCase = get(),
            updateUserProfileUseCase = get(),
            uploadAvatarUseCase = get(),
            fetchAvatarBytesUseCase = get(),
            authRepository = get(),
            signOutUseCase = get(),
            changePasswordUseCase = get(),
            deleteAccountUseCase = get()
        )
    }
    factory {
        UserProfileScreenModel(
            observeUserProfileUseCase = get(),
            getCachedUserProfileUseCase = get(),
            getLibraryItemsUseCase = get(),
            getUserReviewsUseCase = get(),
            toggleReviewLikeUseCase = get(),
            observeFriendsUseCase = get(),
            getFriendshipStatusUseCase = get(),
            sendFriendRequestUseCase = get(),
            acceptFriendRequestUseCase = get(),
            removeFriendUseCase = get()
        )
    }
}
