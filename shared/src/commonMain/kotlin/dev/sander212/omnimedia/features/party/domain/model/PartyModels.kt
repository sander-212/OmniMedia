package dev.sander212.omnimedia.features.party.domain.model

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverCardItem
import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import kotlin.random.Random

object PartyConstants {
    const val MAX_PARTICIPANTS = 8
    const val MAX_GENRES = 5
    const val DEFAULT_DECK_SIZE = 20
    val DECK_SIZE_OPTIONS = listOf(15, 20, 25)
    const val ROOM_TTL_MS = 4L * 60L * 60L * 1000L
}

object PartyRoomCodeFormatter {
    private const val CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
    const val CODE_LENGTH = 6

    fun generateCode(): String {
        return buildString(CODE_LENGTH) {
            repeat(CODE_LENGTH) {
                append(CODE_ALPHABET[Random.nextInt(CODE_ALPHABET.length)])
            }
        }
    }

    fun normalize(raw: String): String {
        return raw
            .uppercase()
            .filter { it.isLetterOrDigit() }
            .take(CODE_LENGTH)
    }

    fun formatDisplay(raw: String): String {
        val clean = normalize(raw)
        return if (clean.length > 3) {
            "${clean.substring(0, 3)}-${clean.substring(3)}"
        } else {
            clean
        }
    }

    fun isValidCode(raw: String): Boolean {
        return normalize(raw).length == CODE_LENGTH
    }
}

enum class PartyRoomStatus {
    LOBBY,
    SWIPING,
    MATCHED_UNANIMOUS,
    RESULTS,
    CLOSED
}

enum class PartyErrorCode {
    INVALID_CODE,
    ROOM_NOT_FOUND,
    ROOM_FULL,
    ROOM_CLOSED,
    NOT_AUTHENTICATED,
    DECK_EMPTY,
    NETWORK_ERROR,
    UNKNOWN
}

class PartyDomainException(
    val errorCode: PartyErrorCode,
    override val message: String = errorCode.name
) : Exception(message)

@Immutable
data class PartyDeckItem(
    val id: Int,
    val title: String,
    val posterUrl: String,
    val tmdbRating: Double,
    val formattedTmdbRating: String,
    val omniRating: Double? = null,
    val formattedOmniRating: String? = null,
    val overview: String,
    val releaseYear: String,
    val genreIds: List<Int>,
    val isMovie: Boolean,
    val mediaType: MediaType
) {
    val mediaKey: String
        get() = MediaKey.canonical(id, isMovie)

    fun toMediaPreview(): MediaPreview {
        return MediaPreview(
            id = id,
            title = title,
            posterUrl = posterUrl,
            rating = formattedTmdbRating,
            isMovie = isMovie,
            mediaType = mediaType
        )
    }

    companion object {
        fun fromDiscoverCard(item: DiscoverCardItem): PartyDeckItem {
            return PartyDeckItem(
                id = item.id,
                title = item.title,
                posterUrl = item.posterUrl,
                tmdbRating = item.tmdbRating,
                formattedTmdbRating = item.formattedTmdbRating,
                omniRating = item.omniRating,
                formattedOmniRating = item.formattedOmniRating,
                overview = item.overview.take(260),
                releaseYear = item.releaseYear,
                genreIds = item.genreIds.take(4),
                isMovie = item.isMovie,
                mediaType = item.mediaType
            )
        }
    }
}

@Immutable
data class PartyParticipant(
    val uid: String,
    val username: String,
    val avatarUrl: String,
    val joinedAt: Long,
    val voteRound: Int = 0,
    val likedMediaKeys: Set<String> = emptySet(),
    val swipedCount: Int = 0,
    val isFinished: Boolean = false,
    val updatedAt: Long = 0L
) {
    fun likesForRound(roundNumber: Int): Set<String> {
        return if (voteRound == roundNumber) likedMediaKeys else emptySet()
    }

    fun swipedForRound(roundNumber: Int): Int {
        return if (voteRound == roundNumber) swipedCount else 0
    }

    fun isFinishedForRound(roundNumber: Int): Boolean {
        return voteRound == roundNumber && isFinished
    }
}

@Immutable
data class PartyRoom(
    val roomCode: String,
    val hostId: String,
    val status: PartyRoomStatus,
    val mediaTypeIndex: Int = 0, // 0 = Any, 1 = Movies, 2 = Series, 3 = Anime
    val genreIds: List<Int> = emptyList(),
    val deckSize: Int = PartyConstants.DEFAULT_DECK_SIZE,
    val roundNumber: Int = 1,
    val deck: List<PartyDeckItem> = emptyList(),
    val winnerMediaKey: String? = null,
    val winnerMatchedAt: Long? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
) {
    val displayCode: String
        get() = PartyRoomCodeFormatter.formatDisplay(roomCode)
}

@Immutable
data class PartyRankedItem(
    val item: PartyDeckItem,
    val likedBy: List<PartyParticipant>,
    val totalParticipants: Int,
    val rank: Int,
    val isMajorityPick: Boolean
) {
    val voteCount: Int
        get() = likedBy.size

    val voteRatio: Float
        get() = if (totalParticipants > 0) (voteCount.toFloat() / totalParticipants.toFloat()).coerceIn(0f, 1f) else 0f
}

@Immutable
data class PartyEvaluation(
    val unanimousWinner: PartyDeckItem? = null,
    val allParticipantsFinished: Boolean = false,
    val finishedCount: Int = 0,
    val totalParticipants: Int = 0,
    val rankedResults: List<PartyRankedItem> = emptyList(),
    val hasClearMajorityWinner: Boolean = false,
    val topTiedItems: List<PartyRankedItem> = emptyList()
)
