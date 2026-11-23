package dev.sander212.omnimedia.features.party.domain.engine

import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyEvaluation
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.domain.model.PartyRankedItem
import dev.sander212.omnimedia.features.party.domain.model.PartyRoom
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomStatus

/**
 * Pure, deterministic matching & ranking engine for Party Mode.
 *
 * Rules:
 * 1. If the room already has a locked unanimous winner, always preserve it.
 * 2. During SWIPING with >= 2 participants, as soon as EVERY active participant
 *    has liked the same item for the current round, that item is an instant
 *    unanimous match and swiping stops for everyone.
 * 3. With 1 participant (solo preview/test), unanimous early stop does not fire
 *    so the user can swipe through the full deck and view ranked results.
 * 4. When all participants finish the deck (or host ends the round early),
 *    items with >= 1 like are ranked by:
 *    - vote count descending
 *    - TMDb rating descending
 *    - original deck order ascending
 * 5. A clear majority winner exists when the #1 item has strictly more votes than #2
 *    (or is the only liked item) AND received more than half of participants' votes
 *    (or >= 2 votes when totalParticipants >= 2).
 */
object PartyMatchEngine {

    fun evaluate(
        room: PartyRoom,
        participants: List<PartyParticipant>
    ): PartyEvaluation {
        val orderedParticipants = participants.sortedBy { it.joinedAt }
        val totalParticipants = orderedParticipants.size
        val round = room.roundNumber
        val deckByKey = room.deck.associateBy { it.mediaKey }

        // 1. Respect an already-locked unanimous winner on the room document.
        if (room.status == PartyRoomStatus.MATCHED_UNANIMOUS && !room.winnerMediaKey.isNullOrBlank()) {
            val lockedWinner = deckByKey[room.winnerMediaKey]
            if (lockedWinner != null) {
                val ranked = buildRankedList(room, orderedParticipants)
                return PartyEvaluation(
                    unanimousWinner = lockedWinner,
                    allParticipantsFinished = true,
                    finishedCount = orderedParticipants.count { it.isFinishedForRound(round) },
                    totalParticipants = totalParticipants,
                    rankedResults = ranked,
                    hasClearMajorityWinner = true,
                    topTiedItems = ranked.take(1)
                )
            }
        }

        // 2. Compute per-media voters for the current round.
        val votersByMediaKey = LinkedHashMap<String, MutableList<PartyParticipant>>()
        for (participant in orderedParticipants) {
            val likes = participant.likesForRound(round)
            for (mediaKey in likes) {
                if (mediaKey in deckByKey) {
                    votersByMediaKey.getOrPut(mediaKey) { mutableListOf() }.add(participant)
                }
            }
        }

        // 3. Check for instant unanimous match when 2+ participants are in the room.
        val detectedUnanimous: PartyDeckItem? = if (
            totalParticipants >= 2 &&
            room.status == PartyRoomStatus.SWIPING
        ) {
            room.deck.firstOrNull { item ->
                val voters = votersByMediaKey[item.mediaKey]
                voters != null && voters.size >= totalParticipants
            }
        } else {
            null
        }

        val finishedCount = orderedParticipants.count { it.isFinishedForRound(round) }
        val allFinished = totalParticipants > 0 && finishedCount >= totalParticipants

        val ranked = buildRankedList(room, orderedParticipants, votersByMediaKey)
        val topVoteCount = ranked.firstOrNull()?.voteCount ?: 0
        val topTied = if (topVoteCount > 0) {
            ranked.filter { it.voteCount == topVoteCount }
        } else {
            emptyList()
        }

        val hasClearMajority = ranked.isNotEmpty() &&
            topTied.size == 1 &&
            (
                (totalParticipants >= 2 && topVoteCount * 2 > totalParticipants) ||
                    (totalParticipants == 1 && topVoteCount == 1)
                )

        return PartyEvaluation(
            unanimousWinner = detectedUnanimous,
            allParticipantsFinished = allFinished,
            finishedCount = finishedCount,
            totalParticipants = totalParticipants,
            rankedResults = ranked,
            hasClearMajorityWinner = hasClearMajority,
            topTiedItems = topTied
        )
    }

    private fun buildRankedList(
        room: PartyRoom,
        orderedParticipants: List<PartyParticipant>,
        precomputedVoters: Map<String, List<PartyParticipant>>? = null
    ): List<PartyRankedItem> {
        val totalParticipants = orderedParticipants.size
        val round = room.roundNumber
        val deckIndexByKey = room.deck.withIndex().associate { it.value.mediaKey to it.index }

        val votersByKey: Map<String, List<PartyParticipant>> = precomputedVoters ?: run {
            val map = LinkedHashMap<String, MutableList<PartyParticipant>>()
            for (participant in orderedParticipants) {
                for (mediaKey in participant.likesForRound(round)) {
                    if (mediaKey in deckIndexByKey) {
                        map.getOrPut(mediaKey) { mutableListOf() }.add(participant)
                    }
                }
            }
            map
        }

        val rawEntries = room.deck.mapNotNull { item ->
            val voters = votersByKey[item.mediaKey].orEmpty()
            if (voters.isEmpty()) null else item to voters
        }

        val sorted = rawEntries.sortedWith(
            compareByDescending<Pair<PartyDeckItem, List<PartyParticipant>>> { it.second.size }
                .thenByDescending { it.first.tmdbRating }
                .thenBy { deckIndexByKey[it.first.mediaKey] ?: Int.MAX_VALUE }
        )

        val highestVotes = sorted.firstOrNull()?.second?.size ?: 0
        val singleLeader = sorted.count { it.second.size == highestVotes } == 1

        return sorted.mapIndexed { index, (item, voters) ->
            val isMajority = index == 0 &&
                singleLeader &&
                totalParticipants >= 2 &&
                voters.size * 2 > totalParticipants

            PartyRankedItem(
                item = item,
                likedBy = voters,
                totalParticipants = totalParticipants,
                rank = index + 1,
                isMajorityPick = isMajority
            )
        }
    }
}
