package dev.sander212.omnimedia.features.party.domain.usecase

import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.domain.model.PartyRoom
import dev.sander212.omnimedia.features.party.domain.repository.PartyRepository
import kotlinx.coroutines.flow.Flow

class CreatePartyRoomUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(
        initialMediaTypeIndex: Int = 0,
        initialGenreIds: List<Int> = emptyList(),
        deckSize: Int = 20
    ): Result<PartyRoom> = repository.createRoom(initialMediaTypeIndex, initialGenreIds, deckSize)
}

class JoinPartyRoomUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(rawRoomCode: String): Result<PartyRoom> =
        repository.joinRoom(rawRoomCode)
}

class ObservePartyRoomUseCase(private val repository: PartyRepository) {
    operator fun invoke(roomCode: String): Flow<PartyRoom?> = repository.observeRoom(roomCode)
}

class ObservePartyParticipantsUseCase(private val repository: PartyRepository) {
    operator fun invoke(roomCode: String): Flow<List<PartyParticipant>> =
        repository.observeParticipants(roomCode)
}

class UpdatePartyPreferencesUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(
        roomCode: String,
        mediaTypeIndex: Int,
        genreIds: List<Int>,
        deckSize: Int
    ): Result<Unit> = repository.updatePreferences(roomCode, mediaTypeIndex, genreIds, deckSize)
}

class StartPartySwipingUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(
        roomCode: String,
        roundNumber: Int,
        deck: List<PartyDeckItem>,
        mediaTypeIndex: Int? = null,
        genreIds: List<Int>? = null,
        deckSize: Int? = null
    ): Result<Unit> = repository.startSwipingSession(
        roomCode = roomCode,
        roundNumber = roundNumber,
        deck = deck,
        mediaTypeIndex = mediaTypeIndex,
        genreIds = genreIds,
        deckSize = deckSize
    )
}

class SyncPartyVoteStateUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(
        roomCode: String,
        roundNumber: Int,
        likedMediaKeys: List<String>,
        swipedCount: Int,
        isFinished: Boolean
    ): Result<Unit> = repository.syncMemberVoteState(
        roomCode = roomCode,
        roundNumber = roundNumber,
        likedMediaKeys = likedMediaKeys,
        swipedCount = swipedCount,
        isFinished = isFinished
    )
}

class LockPartyWinnerUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(roomCode: String, winnerMediaKey: String): Result<Unit> =
        repository.lockUnanimousWinner(roomCode, winnerMediaKey)
}

class FinalizePartyResultsUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(roomCode: String): Result<Unit> =
        repository.finalizeResults(roomCode)
}

class ReturnPartyToLobbyUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(roomCode: String): Result<Unit> =
        repository.returnRoomToLobby(roomCode)
}

class LeavePartyRoomUseCase(private val repository: PartyRepository) {
    suspend operator fun invoke(roomCode: String): Result<Unit> =
        repository.leaveRoom(roomCode)
}
