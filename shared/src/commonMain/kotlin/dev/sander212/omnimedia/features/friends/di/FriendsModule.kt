package dev.sander212.omnimedia.features.friends.di

import dev.sander212.omnimedia.features.friends.data.repository.FriendsRepositoryImpl
import dev.sander212.omnimedia.features.friends.domain.repository.FriendsRepository
import dev.sander212.omnimedia.features.friends.domain.usecase.AcceptFriendRequestUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.DeleteMailNotificationUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.GetFriendshipStatusUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.GetUserFriendsUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.IgnoreFriendRequestUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.MarkAllNotificationsReadUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveFriendsUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveMailNotificationsUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.RemoveFriendUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SearchUsersUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SendFriendRequestUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SendPartyInviteUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ShareMediaWithUserUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ShareProfileWithUserUseCase
import dev.sander212.omnimedia.features.friends.presentation.find.FindFriendsScreenModel
import dev.sander212.omnimedia.features.friends.presentation.mail.MailScreenModel
import org.koin.dsl.module

val friendsModule = module {
    single<FriendsRepository> { FriendsRepositoryImpl(get()) }

    factory { ObserveFriendsUseCase(get()) }
    factory { GetUserFriendsUseCase(get()) }
    factory { GetFriendshipStatusUseCase(get()) }
    factory { SearchUsersUseCase(get()) }
    factory { SendFriendRequestUseCase(get()) }
    factory { AcceptFriendRequestUseCase(get()) }
    factory { IgnoreFriendRequestUseCase(get()) }
    factory { RemoveFriendUseCase(get()) }
    factory { ObserveMailNotificationsUseCase(get()) }
    factory { MarkAllNotificationsReadUseCase(get()) }
    factory { DeleteMailNotificationUseCase(get()) }
    factory { ShareMediaWithUserUseCase(get()) }
    factory { ShareProfileWithUserUseCase(get()) }
    factory { SendPartyInviteUseCase(get()) }

    factory { FindFriendsScreenModel(get(), get(), get(), get(), get()) }
    factory { MailScreenModel(get(), get(), get(), get(), get()) }
}
