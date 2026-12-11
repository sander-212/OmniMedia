package dev.sander212.omnimedia.features.party.presentation

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import dev.sander212.omnimedia.features.party.domain.model.PartyConstants
import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyErrorCode
import dev.sander212.omnimedia.features.party.domain.model.PartyEvaluation
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.domain.model.PartyRoom
import dev.sander212.omnimedia.features.search.presentation.GenreUiModel
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*

enum class PartyStage {
    ENTRY,
    LOBBY,
    SWIPING,
    WAITING_OTHERS,
    MATCHED_UNANIMOUS,
    RESULTS
}

val PartyMasterGenres: List<GenreUiModel> = listOf(
    GenreUiModel(28, Res.string.genre_action, Color(0xFFD32F2F)),
    GenreUiModel(12, Res.string.genre_adventure, Color(0xFFF57C00)),
    GenreUiModel(16, Res.string.genre_animation, Color(0xFF2E7D32)),
    GenreUiModel(35, Res.string.genre_comedy, Color(0xFFF57F17)),
    GenreUiModel(80, Res.string.genre_crime, Color(0xFF1565C0)),
    GenreUiModel(99, Res.string.genre_documentary, Color(0xFF6A1B9A)),
    GenreUiModel(18, Res.string.genre_drama, Color(0xFF00838F)),
    GenreUiModel(10751, Res.string.genre_family, Color(0xFF0277BD)),
    GenreUiModel(14, Res.string.genre_fantasy, Color(0xFF4527A0)),
    GenreUiModel(36, Res.string.genre_history, Color(0xFF4E342E)),
    GenreUiModel(27, Res.string.genre_horror, Color(0xFF37474F)),
    GenreUiModel(10402, Res.string.genre_music, Color(0xFFC2185B)),
    GenreUiModel(9648, Res.string.genre_mystery, Color(0xFF283593)),
    GenreUiModel(10749, Res.string.genre_romance, Color(0xFFD84315)),
    GenreUiModel(878, Res.string.genre_scifi, Color(0xFF00695C)),
    GenreUiModel(53, Res.string.genre_thriller, Color(0xFF424242)),
    GenreUiModel(10752, Res.string.genre_war, Color(0xFF558B2F)),
    GenreUiModel(37, Res.string.genre_western, Color(0xFF6D4C41)),
    GenreUiModel(10762, Res.string.genre_kids, Color(0xFFE91E63))
)

@Immutable
data class PartyState(
    val stage: PartyStage = PartyStage.ENTRY,
    val currentUserId: String = "",
    val joinCodeInput: String = "",
    val isCreatingRoom: Boolean = false,
    val isJoiningRoom: Boolean = false,
    val isStartingRound: Boolean = false,
    val errorCode: PartyErrorCode? = null,
    val room: PartyRoom? = null,
    val participants: List<PartyParticipant> = emptyList(),
    val evaluation: PartyEvaluation = PartyEvaluation(),
    val availableGenres: List<GenreUiModel> = PartyMasterGenres,
    val profileFavoriteGenres: List<Int> = emptyList(),
    val localCardIndex: Int = 0,
    val localLikedKeys: Set<String> = emptySet(),
    val localFinished: Boolean = false,
    val invitedUserIds: Set<String> = emptySet(),
    val highlightedTieWinnerKey: String? = null,
    val tiePickScrollNonce: Int = 0,
    val addedToPlanKeys: Set<String> = emptySet(),
    val addingToPlanKeys: Set<String> = emptySet(),
    val isInviteSheetOpen: Boolean = false,
    val isGenrePickerOpen: Boolean = false,
    val isLeaveConfirmVisible: Boolean = false,
    val roomClosedNotice: Boolean = false
) {
    val isHost: Boolean
        get() = room != null && currentUserId.isNotBlank() && room.hostId == currentUserId

    val deck: List<PartyDeckItem>
        get() = room?.deck.orEmpty()

    val currentCard: PartyDeckItem?
        get() = deck.getOrNull(localCardIndex)

    val nextCard: PartyDeckItem?
        get() = deck.getOrNull(localCardIndex + 1)

    val thirdCard: PartyDeckItem?
        get() = deck.getOrNull(localCardIndex + 2)

    val canInviteMore: Boolean
        get() = participants.size < PartyConstants.MAX_PARTICIPANTS

    val participantUids: Set<String>
        get() = participants.map { it.uid }.toSet()
}

sealed interface PartyEvent {
    data class OnInit(val initialRoomCode: String?) : PartyEvent
    data class OnJoinCodeChanged(val rawInput: String) : PartyEvent
    data object OnCreateRoom : PartyEvent
    data object OnJoinRoomClicked : PartyEvent
    data object OnDismissError : PartyEvent

    // Lobby controls
    data class OnMediaTypeSelected(val index: Int) : PartyEvent
    data class OnToggleGenre(val genreId: Int) : PartyEvent
    data class OnRemoveGenre(val genreId: Int) : PartyEvent
    data object OnApplyProfileGenres : PartyEvent
    data class OnDeckSizeSelected(val deckSize: Int) : PartyEvent
    data class OnSetGenrePickerOpen(val open: Boolean) : PartyEvent
    data class OnSetInviteSheetOpen(val open: Boolean) : PartyEvent
    data class OnInviteFriend(val friendUid: String) : PartyEvent
    data object OnStartSwiping : PartyEvent

    // Swiping controls
    data object OnSwipeRight : PartyEvent
    data object OnSwipeLeft : PartyEvent
    data object OnFinishEarlyAsHost : PartyEvent

    // Post-round controls
    data object OnPickRandomTieWinner : PartyEvent
    data class OnAddToPlanToWatch(val item: PartyDeckItem) : PartyEvent
    data object OnBackToLobby : PartyEvent
    data object OnQuickRematch : PartyEvent

    // Leave controls
    data class OnSetLeaveConfirmVisible(val visible: Boolean) : PartyEvent
    data object OnConfirmLeaveRoom : PartyEvent
}
