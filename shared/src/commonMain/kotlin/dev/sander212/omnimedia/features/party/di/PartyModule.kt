package dev.sander212.omnimedia.features.party.di

import dev.sander212.omnimedia.features.party.data.repository.PartyRepositoryImpl
import dev.sander212.omnimedia.features.party.domain.repository.PartyRepository
import dev.sander212.omnimedia.features.party.domain.usecase.CreatePartyRoomUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.FinalizePartyResultsUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.JoinPartyRoomUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.LeavePartyRoomUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.LockPartyWinnerUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.ObservePartyParticipantsUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.ObservePartyRoomUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.ReturnPartyToLobbyUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.StartPartySwipingUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.SyncPartyVoteStateUseCase
import dev.sander212.omnimedia.features.party.domain.usecase.UpdatePartyPreferencesUseCase
import dev.sander212.omnimedia.features.party.presentation.PartyScreenModel
import org.koin.dsl.module

val partyModule = module {
    single<PartyRepository> { PartyRepositoryImpl(get()) }

    factory { CreatePartyRoomUseCase(get()) }
    factory { JoinPartyRoomUseCase(get()) }
    factory { ObservePartyRoomUseCase(get()) }
    factory { ObservePartyParticipantsUseCase(get()) }
    factory { UpdatePartyPreferencesUseCase(get()) }
    factory { StartPartySwipingUseCase(get()) }
    factory { SyncPartyVoteStateUseCase(get()) }
    factory { LockPartyWinnerUseCase(get()) }
    factory { FinalizePartyResultsUseCase(get()) }
    factory { ReturnPartyToLobbyUseCase(get()) }
    factory { LeavePartyRoomUseCase(get()) }

    factory {
        PartyScreenModel(
            createPartyRoomUseCase = get(),
            joinPartyRoomUseCase = get(),
            observePartyRoomUseCase = get(),
            observePartyParticipantsUseCase = get(),
            updatePartyPreferencesUseCase = get(),
            startPartySwipingUseCase = get(),
            syncPartyVoteStateUseCase = get(),
            lockPartyWinnerUseCase = get(),
            finalizePartyResultsUseCase = get(),
            returnPartyToLobbyUseCase = get(),
            leavePartyRoomUseCase = get(),
            sendPartyInviteUseCase = get(),
            getDiscoverCandidatesUseCase = get(),
            getUserProfileUseCase = get(),
            getLibraryItemsUseCase = get(),
            addMediaToListUseCase = get(),
            reviewRepository = get()
        )
    }
}
