package dev.sander212.omnimedia.features.party.domain.repository

import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.domain.model.PartyRoom
import kotlinx.coroutines.flow.Flow

interface PartyRepository {
    suspend fun createRoom(
        initialMediaTypeIndex: Int = 0,
        initialGenreIds: List<Int> = emptyList(),
        deckSize: Int = 20
    ): Result<PartyRoom>

    suspend fun joinRoom(rawRoomCode: String): Result<PartyRoom>

    fun observeRoom(roomCode: String): Flow<PartyRoom?>

    fun observeParticipants(roomCode: String): Flow<List<PartyParticipant>>

    suspend fun updatePreferences(
        roomCode: String,
        mediaTypeIndex: Int,
        genreIds: List<Int>,
        deckSize: Int
    ): Result<Unit>

    suspend fun startSwipingSession(
        roomCode: String,
        roundNumber: Int,
        deck: List<PartyDeckItem>,
        mediaTypeIndex: Int? = null,
        genreIds: List<Int>? = null,
        deckSize: Int? = null
    ): Result<Unit>

    suspend fun syncMemberVoteState(
        roomCode: String,
        roundNumber: Int,
        likedMediaKeys: List<String>,
        swipedCount: Int,
        isFinished: Boolean
    ): Result<Unit>

    suspend fun lockUnanimousWinner(
        roomCode: String,
        winnerMediaKey: String
    ): Result<Unit>

    suspend fun finalizeResults(roomCode: String): Result<Unit>

    suspend fun returnRoomToLobby(roomCode: String): Result<Unit>

    suspend fun leaveRoom(roomCode: String): Result<Unit>
}
