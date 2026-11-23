package dev.sander212.omnimedia

import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.party.domain.engine.PartyMatchEngine
import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.domain.model.PartyRoom
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomCodeFormatter
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartyMatchEngineTest {

    private fun sampleDeck(): List<PartyDeckItem> = listOf(
        PartyDeckItem(
            id = 101,
            title = "Dune: Part Two",
            posterUrl = "https://img/101.jpg",
            tmdbRating = 8.4,
            formattedTmdbRating = "8.4",
            overview = "Sci-fi epic",
            releaseYear = "2024",
            genreIds = listOf(878, 12),
            isMovie = true,
            mediaType = MediaType.MOVIE
        ),
        PartyDeckItem(
            id = 102,
            title = "Inception",
            posterUrl = "https://img/102.jpg",
            tmdbRating = 8.8,
            formattedTmdbRating = "8.8",
            overview = "Dream heist",
            releaseYear = "2010",
            genreIds = listOf(878, 53),
            isMovie = true,
            mediaType = MediaType.MOVIE
        ),
        PartyDeckItem(
            id = 103,
            title = "Interstellar",
            posterUrl = "https://img/103.jpg",
            tmdbRating = 8.6,
            formattedTmdbRating = "8.6",
            overview = "Space voyage",
            releaseYear = "2014",
            genreIds = listOf(878, 18),
            isMovie = true,
            mediaType = MediaType.MOVIE
        ),
        PartyDeckItem(
            id = 104,
            title = "Blade Runner 2049",
            posterUrl = "https://img/104.jpg",
            tmdbRating = 8.0,
            formattedTmdbRating = "8.0",
            overview = "Neon noir",
            releaseYear = "2017",
            genreIds = listOf(878, 53),
            isMovie = true,
            mediaType = MediaType.MOVIE
        )
    )

    private fun sampleRoom(
        status: PartyRoomStatus = PartyRoomStatus.SWIPING,
        roundNumber: Int = 1,
        winnerMediaKey: String? = null
    ) = PartyRoom(
        roomCode = "X7K9P2",
        hostId = "u1",
        status = status,
        roundNumber = roundNumber,
        deck = sampleDeck(),
        winnerMediaKey = winnerMediaKey
    )

    private fun participant(
        uid: String,
        joinedAt: Long,
        likes: Set<String> = emptySet(),
        swiped: Int = 0,
        finished: Boolean = false,
        round: Int = 1
    ) = PartyParticipant(
        uid = uid,
        username = "User_$uid",
        avatarUrl = "",
        joinedAt = joinedAt,
        voteRound = round,
        likedMediaKeys = likes,
        swipedCount = swiped,
        isFinished = finished
    )

    @Test
    fun roomCodeFormatterNormalizesAndFormatsCorrectly() {
        assertEquals("X7K9P2", PartyRoomCodeFormatter.normalize(" x7k-9p2 "))
        assertEquals("X7K-9P2", PartyRoomCodeFormatter.formatDisplay("x7k9p2"))
        assertEquals("X7K", PartyRoomCodeFormatter.formatDisplay("x7k"))
        assertTrue(PartyRoomCodeFormatter.isValidCode("X7K-9P2"))
        assertFalse(PartyRoomCodeFormatter.isValidCode("X7K"))

        val generated = PartyRoomCodeFormatter.generateCode()
        assertEquals(6, generated.length)
        assertTrue(PartyRoomCodeFormatter.isValidCode(generated))
    }

    @Test
    fun duoUnanimousMatchTriggersImmediately() {
        val room = sampleRoom()
        val p1 = participant("u1", 1L, likes = setOf("MOVIE_101", "MOVIE_102"), swiped = 2)
        val p2 = participant("u2", 2L, likes = setOf("MOVIE_102"), swiped = 2)

        val eval = PartyMatchEngine.evaluate(room, listOf(p1, p2))

        assertNotNull(eval.unanimousWinner)
        assertEquals("MOVIE_102", eval.unanimousWinner.mediaKey)
    }

    @Test
    fun fourPlayersThreeLikesDoesNotTriggerEarlyUnanimousAndRanksFirstAtEnd() {
        val room = sampleRoom()
        val p1 = participant("u1", 1L, likes = setOf("MOVIE_101", "MOVIE_104"), swiped = 4, finished = true)
        val p2 = participant("u2", 2L, likes = setOf("MOVIE_101"), swiped = 4, finished = true)
        val p3 = participant("u3", 3L, likes = setOf("MOVIE_101", "MOVIE_103"), swiped = 4, finished = true)
        val p4 = participant("u4", 4L, likes = setOf("MOVIE_103"), swiped = 4, finished = true)

        val eval = PartyMatchEngine.evaluate(room, listOf(p1, p2, p3, p4))

        assertNull(eval.unanimousWinner)
        assertTrue(eval.allParticipantsFinished)
        assertTrue(eval.hasClearMajorityWinner)
        assertEquals(3, eval.rankedResults.size)

        val first = eval.rankedResults[0]
        assertEquals("MOVIE_101", first.item.mediaKey)
        assertEquals(3, first.voteCount)
        assertEquals(4, first.totalParticipants)
        assertTrue(first.isMajorityPick)

        val second = eval.rankedResults[1]
        assertEquals("MOVIE_103", second.item.mediaKey)
        assertEquals(2, second.voteCount)

        val third = eval.rankedResults[2]
        assertEquals("MOVIE_104", third.item.mediaKey)
        assertEquals(1, third.voteCount)
    }

    @Test
    fun fourPlayersAllLikeSameTitleTriggersInstantUnanimousMatch() {
        val room = sampleRoom()
        val p1 = participant("u1", 1L, likes = setOf("MOVIE_103"), swiped = 3)
        val p2 = participant("u2", 2L, likes = setOf("MOVIE_103"), swiped = 3)
        val p3 = participant("u3", 3L, likes = setOf("MOVIE_103"), swiped = 3)
        val p4 = participant("u4", 4L, likes = setOf("MOVIE_103"), swiped = 3)

        val eval = PartyMatchEngine.evaluate(room, listOf(p1, p2, p3, p4))

        assertNotNull(eval.unanimousWinner)
        assertEquals("MOVIE_103", eval.unanimousWinner.mediaKey)
    }

    @Test
    fun tiedTopVotesSortsByTmdbRatingAndExposesTopTiedItems() {
        val room = sampleRoom()
        // MOVIE_101 (8.4) gets 2 votes, MOVIE_102 (8.8) gets 2 votes -> MOVIE_102 ranks first, no single majority winner
        val p1 = participant("u1", 1L, likes = setOf("MOVIE_101", "MOVIE_102"), swiped = 4, finished = true)
        val p2 = participant("u2", 2L, likes = setOf("MOVIE_101"), swiped = 4, finished = true)
        val p3 = participant("u3", 3L, likes = setOf("MOVIE_102"), swiped = 4, finished = true)
        val p4 = participant("u4", 4L, likes = setOf("MOVIE_104"), swiped = 4, finished = true)

        val eval = PartyMatchEngine.evaluate(room, listOf(p1, p2, p3, p4))

        assertNull(eval.unanimousWinner)
        assertFalse(eval.hasClearMajorityWinner)
        assertEquals(2, eval.topTiedItems.size)
        assertEquals("MOVIE_102", eval.rankedResults[0].item.mediaKey)
        assertEquals("MOVIE_101", eval.rankedResults[1].item.mediaKey)
        assertEquals("MOVIE_104", eval.rankedResults[2].item.mediaKey)
    }

    @Test
    fun soloParticipantDoesNotFalseTriggerInstantUnanimous() {
        val room = sampleRoom()
        val p1 = participant("u1", 1L, likes = setOf("MOVIE_101"), swiped = 1, finished = false)

        val eval = PartyMatchEngine.evaluate(room, listOf(p1))

        assertNull(eval.unanimousWinner)
        assertFalse(eval.allParticipantsFinished)
    }

    @Test
    fun staleVotesFromPreviousRoundAreIgnored() {
        val room = sampleRoom(roundNumber = 2)
        val p1 = participant("u1", 1L, likes = setOf("MOVIE_101"), swiped = 4, finished = true, round = 1)
        val p2 = participant("u2", 2L, likes = setOf("MOVIE_101"), swiped = 4, finished = true, round = 1)

        val eval = PartyMatchEngine.evaluate(room, listOf(p1, p2))

        assertNull(eval.unanimousWinner)
        assertFalse(eval.allParticipantsFinished)
        assertTrue(eval.rankedResults.isEmpty())
    }

    @Test
    fun lockedUnanimousWinnerPersistsOnRoomDocument() {
        val room = sampleRoom(status = PartyRoomStatus.MATCHED_UNANIMOUS, winnerMediaKey = "MOVIE_104")
        val p1 = participant("u1", 1L, likes = setOf("MOVIE_104"), swiped = 4)

        val eval = PartyMatchEngine.evaluate(room, listOf(p1))

        assertNotNull(eval.unanimousWinner)
        assertEquals("MOVIE_104", eval.unanimousWinner.mediaKey)
    }
}
