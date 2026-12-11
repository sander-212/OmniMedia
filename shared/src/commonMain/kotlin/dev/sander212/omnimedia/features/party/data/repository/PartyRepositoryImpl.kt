package dev.sander212.omnimedia.features.party.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.Source
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.party.domain.model.PartyConstants
import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyDomainException
import dev.sander212.omnimedia.features.party.domain.model.PartyErrorCode
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.domain.model.PartyRoom
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomCodeFormatter
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomStatus
import dev.sander212.omnimedia.features.party.domain.repository.PartyRepository
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.time.Clock

@Serializable
private data class PartyDeckItemDto(
    val id: Int = 0,
    val title: String = "",
    val posterUrl: String = "",
    val tmdbRating: Double = 0.0,
    val formattedTmdbRating: String = "0.0",
    val omniRating: Double? = null,
    val formattedOmniRating: String? = null,
    val overview: String = "",
    val releaseYear: String = "",
    val genreIds: List<Int> = emptyList(),
    val isMovie: Boolean = true,
    val mediaType: String = "MOVIE"
)

@Serializable
private data class PartyRoomDto(
    val roomCode: String = "",
    val hostId: String = "",
    val status: String = "LOBBY",
    val mediaTypeIndex: Int = 0,
    val genreIds: List<Int> = emptyList(),
    val deckSize: Int = PartyConstants.DEFAULT_DECK_SIZE,
    val roundNumber: Int = 1,
    val deckJson: String = "[]",
    val winnerMediaKey: String? = null,
    val winnerMatchedAt: Long? = null,
    val participantCount: Int = 1,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L
)

@Serializable
private data class PartyMemberDto(
    val uid: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val joinedAt: Long = 0L,
    val voteRound: Int = 0,
    val likedMediaKeys: List<String> = emptyList(),
    val swipedCount: Int = 0,
    val isFinished: Boolean = false,
    val updatedAt: Long = 0L
)

private sealed interface JoinTransactionOutcome {
    data class Joined(val room: PartyRoom) : JoinTransactionOutcome
    data class Failed(val errorCode: PartyErrorCode) : JoinTransactionOutcome
}

class PartyRepositoryImpl(
    private val userRepository: UserRepository
) : PartyRepository {

    private val firestore = Firebase.firestore
    private val auth = Firebase.auth
    private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var lastStaleCleanupAtMs: Long = 0L

    private val compactJson = Json {
        ignoreUnknownKeys = true
        isLenient = true
        explicitNulls = false
    }

    companion object {
        private const val COLLECTION_PARTY_ROOMS = "party_rooms"
        private const val SUBCOLLECTION_MEMBERS = "members"
        private const val MAX_CODE_GEN_ATTEMPTS = 8
        private const val MAX_STREAM_RETRIES = 8L
        private const val STALE_CLEANUP_COOLDOWN_MS = 15L * 60L * 1000L
        private const val STALE_CLEANUP_BATCH_LIMIT = 15
    }

    private fun roomDocRef(code: String) =
        firestore.collection(COLLECTION_PARTY_ROOMS).document(code)

    private fun membersColRef(code: String) =
        roomDocRef(code).collection(SUBCOLLECTION_MEMBERS)

    private suspend fun resolveCurrentUserIdentity(): Triple<String, String, String> {
        val currentUser = auth.currentUser
            ?: throw PartyDomainException(PartyErrorCode.NOT_AUTHENTICATED)
        val uid = currentUser.uid

        val profile = runCatching { userRepository.getUserProfile(uid).getOrNull() }.getOrNull()
        val username = profile?.username?.takeIf { it.isNotBlank() }
            ?: currentUser.displayName?.takeIf { it.isNotBlank() }
            ?: "Player"
        val avatarUrl = profile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: currentUser.photoURL?.takeIf { it.isNotBlank() }
            ?: ""

        return Triple(uid, username, avatarUrl)
    }

    override suspend fun createRoom(
        initialMediaTypeIndex: Int,
        initialGenreIds: List<Int>,
        deckSize: Int
    ): Result<PartyRoom> {
        return try {
            val (uid, username, avatarUrl) = resolveCurrentUserIdentity()
            val now = Clock.System.now().toEpochMilliseconds()
            scheduleStaleRoomsCleanupIfNeeded(now)

            val clampedDeckSize = deckSize.coerceIn(10, 30)
            val clampedGenres = initialGenreIds.distinct().take(PartyConstants.MAX_GENRES)
            val clampedMediaType = initialMediaTypeIndex.coerceIn(0, 3)

            var createdCode: String? = null
            var createdRoomDto: PartyRoomDto? = null

            for (attempt in 0 until MAX_CODE_GEN_ATTEMPTS) {
                val candidate = PartyRoomCodeFormatter.generateCode()
                val candidateRoomRef = roomDocRef(candidate)
                val existing = candidateRoomRef.get(Source.SERVER)
                if (existing.exists) {
                    val parsed = parseRoomDoc(existing)
                    val isExpired = parsed == null ||
                        parsed.status == PartyRoomStatus.CLOSED ||
                        (now - parsed.updatedAt) > PartyConstants.ROOM_TTL_MS
                    if (!isExpired) continue
                    deleteRoomCompletely(candidate)
                }

                val roomDto = PartyRoomDto(
                    roomCode = candidate,
                    hostId = uid,
                    status = PartyRoomStatus.LOBBY.name,
                    mediaTypeIndex = clampedMediaType,
                    genreIds = clampedGenres,
                    deckSize = clampedDeckSize,
                    roundNumber = 1,
                    deckJson = "[]",
                    winnerMediaKey = null,
                    winnerMatchedAt = null,
                    participantCount = 1,
                    createdAt = now,
                    updatedAt = now
                )
                val hostMemberDto = PartyMemberDto(
                    uid = uid,
                    username = username,
                    avatarUrl = avatarUrl,
                    joinedAt = now,
                    voteRound = 0,
                    likedMediaKeys = emptyList(),
                    swipedCount = 0,
                    isFinished = false,
                    updatedAt = now
                )

                val claimed = firestore.runTransaction {
                    val snap = get(candidateRoomRef)
                    if (snap.exists) {
                        false
                    } else {
                        set(candidateRoomRef, roomDto)
                        set(membersColRef(candidate).document(uid), hostMemberDto)
                        true
                    }
                }
                if (claimed) {
                    createdCode = candidate
                    createdRoomDto = roomDto
                    break
                }
            }

            val code = createdCode
                ?: return Result.failure(
                    PartyDomainException(PartyErrorCode.UNKNOWN, "Could not allocate a unique room code")
                )
            val roomDto = createdRoomDto!!

            Result.success(
                PartyRoom(
                    roomCode = code,
                    hostId = uid,
                    status = PartyRoomStatus.LOBBY,
                    mediaTypeIndex = roomDto.mediaTypeIndex,
                    genreIds = roomDto.genreIds,
                    deckSize = roomDto.deckSize,
                    roundNumber = 1,
                    deck = emptyList(),
                    winnerMediaKey = null,
                    winnerMatchedAt = null,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: PartyDomainException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override suspend fun joinRoom(rawRoomCode: String): Result<PartyRoom> {
        return try {
            val normalizedCode = PartyRoomCodeFormatter.normalize(rawRoomCode)
            if (!PartyRoomCodeFormatter.isValidCode(normalizedCode)) {
                return Result.failure(PartyDomainException(PartyErrorCode.INVALID_CODE))
            }

            val (uid, username, avatarUrl) = resolveCurrentUserIdentity()
            val now = Clock.System.now().toEpochMilliseconds()
            scheduleStaleRoomsCleanupIfNeeded(now)

            val roomRef = roomDocRef(normalizedCode)
            val memberRef = membersColRef(normalizedCode).document(uid)
            val fallbackMemberCount = runCatching {
                membersColRef(normalizedCode).get(Source.SERVER).documents.size
            }.getOrDefault(0)

            // Never throw Kotlin exceptions inside runTransaction (crashes iOS ObjC bridge).
            val outcome = firestore.runTransaction {
                val docSnap = get(roomRef)
                val existingMemberSnap = get(memberRef)

                if (!docSnap.exists) {
                    return@runTransaction JoinTransactionOutcome.Failed(PartyErrorCode.ROOM_NOT_FOUND)
                }
                val room = parseRoomDoc(docSnap)
                    ?: return@runTransaction JoinTransactionOutcome.Failed(PartyErrorCode.ROOM_NOT_FOUND)

                if (room.status == PartyRoomStatus.CLOSED ||
                    (room.updatedAt > 0L && (now - room.updatedAt) > PartyConstants.ROOM_TTL_MS)
                ) {
                    return@runTransaction JoinTransactionOutcome.Failed(PartyErrorCode.ROOM_CLOSED)
                }

                val trackedCount = readOptionalInt(docSnap, "participantCount") ?: fallbackMemberCount
                if (!existingMemberSnap.exists) {
                    if (trackedCount <= 0 && room.updatedAt > 0L && (now - room.updatedAt) > 60_000L) {
                        return@runTransaction JoinTransactionOutcome.Failed(PartyErrorCode.ROOM_CLOSED)
                    }
                    if (room.status != PartyRoomStatus.LOBBY) {
                        return@runTransaction JoinTransactionOutcome.Failed(PartyErrorCode.ROOM_CLOSED)
                    }
                    if (trackedCount >= PartyConstants.MAX_PARTICIPANTS) {
                        return@runTransaction JoinTransactionOutcome.Failed(PartyErrorCode.ROOM_FULL)
                    }

                    val memberDto = PartyMemberDto(
                        uid = uid,
                        username = username,
                        avatarUrl = avatarUrl,
                        joinedAt = now,
                        voteRound = 0,
                        likedMediaKeys = emptyList(),
                        swipedCount = 0,
                        isFinished = false,
                        updatedAt = now
                    )
                    set(memberRef, memberDto)
                    updateFields(roomRef) {
                        "participantCount" to (trackedCount + 1)
                        "updatedAt" to now
                    }
                } else {
                    // Rejoining same room: refresh username/avatar cleanly without wiping votes
                    updateFields(memberRef) {
                        "uid" to uid
                        "username" to username
                        "avatarUrl" to avatarUrl
                        "updatedAt" to now
                    }
                }

                JoinTransactionOutcome.Joined(room)
            }

            when (outcome) {
                is JoinTransactionOutcome.Joined -> Result.success(outcome.room)
                is JoinTransactionOutcome.Failed -> Result.failure(PartyDomainException(outcome.errorCode))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: PartyDomainException) {
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override fun observeRoom(roomCode: String): Flow<PartyRoom?> {
        val code = PartyRoomCodeFormatter.normalize(roomCode)
        return roomDocRef(code)
            .snapshots(includeMetadataChanges = true)
            .transform { snapshot ->
                if (!snapshot.exists) {
                    // Firestore transactions bypass local cache, so the first snapshot right after
                    // createRoom/joinRoom can be a stale cached miss. Wait for server confirmation
                    // before declaring the room closed/deleted.
                    if (!snapshot.metadata.isFromCache) {
                        emit(null)
                    }
                } else {
                    emit(parseRoomDoc(snapshot))
                }
            }
            .distinctUntilChanged()
            .retryWhen { cause, attempt ->
                if (cause is CancellationException || attempt >= MAX_STREAM_RETRIES) {
                    false
                } else {
                    delay((1_000L * (1L shl attempt.toInt().coerceAtMost(3))).coerceAtMost(8_000L))
                    true
                }
            }
    }

    override fun observeParticipants(roomCode: String): Flow<List<PartyParticipant>> {
        val code = PartyRoomCodeFormatter.normalize(roomCode)
        var lastKnown: List<PartyParticipant> = emptyList()
        return membersColRef(code)
            .snapshots(includeMetadataChanges = true)
            .transform { querySnapshot ->
                if (querySnapshot.documents.isEmpty() && querySnapshot.metadata.isFromCache) {
                    return@transform
                }
                val parsed = querySnapshot.documents
                    .mapNotNull { parseMemberDoc(it) }
                    .sortedBy { it.joinedAt }
                emit(parsed)
            }
            .distinctUntilChanged()
            .onEach { list -> lastKnown = list }
            .retryWhen { cause, attempt ->
                if (cause is CancellationException || attempt >= MAX_STREAM_RETRIES) {
                    false
                } else {
                    delay((1_000L * (1L shl attempt.toInt().coerceAtMost(3))).coerceAtMost(8_000L))
                    true
                }
            }
            .catch { emit(lastKnown) }
    }

    override suspend fun updatePreferences(
        roomCode: String,
        mediaTypeIndex: Int,
        genreIds: List<Int>,
        deckSize: Int
    ): Result<Unit> {
        return try {
            val code = PartyRoomCodeFormatter.normalize(roomCode)
            val now = Clock.System.now().toEpochMilliseconds()
            roomDocRef(code).updateFields {
                "mediaTypeIndex" to mediaTypeIndex.coerceIn(0, 3)
                "genreIds" to genreIds.distinct().take(PartyConstants.MAX_GENRES)
                "deckSize" to deckSize.coerceIn(10, 30)
                "updatedAt" to now
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override suspend fun startSwipingSession(
        roomCode: String,
        roundNumber: Int,
        deck: List<PartyDeckItem>,
        mediaTypeIndex: Int?,
        genreIds: List<Int>?,
        deckSize: Int?
    ): Result<Unit> {
        return try {
            val code = PartyRoomCodeFormatter.normalize(roomCode)
            val now = Clock.System.now().toEpochMilliseconds()
            val deckDtos = deck.map { item ->
                PartyDeckItemDto(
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
                    mediaType = item.mediaType.name
                )
            }
            val encodedDeck = compactJson.encodeToString(deckDtos)

            roomDocRef(code).updateFields {
                "status" to PartyRoomStatus.SWIPING.name
                "roundNumber" to roundNumber
                "deckJson" to encodedDeck
                "winnerMediaKey" to ""
                "winnerMatchedAt" to 0L
                "updatedAt" to now
                if (mediaTypeIndex != null) {
                    "mediaTypeIndex" to mediaTypeIndex.coerceIn(0, 3)
                }
                if (genreIds != null) {
                    "genreIds" to genreIds.distinct().take(PartyConstants.MAX_GENRES)
                }
                if (deckSize != null) {
                    "deckSize" to deckSize.coerceIn(10, 30)
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override suspend fun syncMemberVoteState(
        roomCode: String,
        roundNumber: Int,
        likedMediaKeys: List<String>,
        swipedCount: Int,
        isFinished: Boolean
    ): Result<Unit> {
        return try {
            val uid = auth.currentUser?.uid
                ?: return Result.failure(PartyDomainException(PartyErrorCode.NOT_AUTHENTICATED))
            val code = PartyRoomCodeFormatter.normalize(roomCode)
            val now = Clock.System.now().toEpochMilliseconds()

            membersColRef(code).document(uid).updateFields {
                "voteRound" to roundNumber
                "likedMediaKeys" to likedMediaKeys.distinct()
                "swipedCount" to swipedCount
                "isFinished" to isFinished
                "updatedAt" to now
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override suspend fun lockUnanimousWinner(
        roomCode: String,
        winnerMediaKey: String
    ): Result<Unit> {
        return try {
            val code = PartyRoomCodeFormatter.normalize(roomCode)
            val now = Clock.System.now().toEpochMilliseconds()
            roomDocRef(code).updateFields {
                "status" to PartyRoomStatus.MATCHED_UNANIMOUS.name
                "winnerMediaKey" to winnerMediaKey
                "winnerMatchedAt" to now
                "updatedAt" to now
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override suspend fun finalizeResults(roomCode: String): Result<Unit> {
        return try {
            val code = PartyRoomCodeFormatter.normalize(roomCode)
            val now = Clock.System.now().toEpochMilliseconds()
            roomDocRef(code).updateFields {
                "status" to PartyRoomStatus.RESULTS.name
                "updatedAt" to now
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override suspend fun returnRoomToLobby(roomCode: String): Result<Unit> {
        return try {
            val code = PartyRoomCodeFormatter.normalize(roomCode)
            val now = Clock.System.now().toEpochMilliseconds()
            roomDocRef(code).updateFields {
                "status" to PartyRoomStatus.LOBBY.name
                "winnerMediaKey" to ""
                "winnerMatchedAt" to 0L
                "updatedAt" to now
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(mapUnexpectedException(e))
        }
    }

    override suspend fun leaveRoom(roomCode: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val code = PartyRoomCodeFormatter.normalize(roomCode)
        if (code.isBlank()) return Result.success(Unit)

        // Fire-and-forget on an app-level scope so leaving & deleting completes cleanly even if ScreenModel disposes immediately.
        cleanupScope.launch {
            runCatching {
                val roomRef = roomDocRef(code)
                val myMemberRef = membersColRef(code).document(uid)
                val candidateRefs = runCatching {
                    membersColRef(code).get().documents
                        .filter { it.id != uid }
                        .take(PartyConstants.MAX_PARTICIPANTS)
                        .map { it.reference }
                }.getOrDefault(emptyList())

                val now = Clock.System.now().toEpochMilliseconds()
                val shouldCleanEmpty = firestore.runTransaction {
                    val roomSnap = get(roomRef)
                    val myMemberSnap = get(myMemberRef)
                    val candidateSnaps = candidateRefs.map { get(it) }

                    val survivingMembers = candidateSnaps
                        .filter { it.exists }
                        .mapNotNull { parseMemberDoc(it) }
                        .filter { it.uid != uid }
                        .sortedBy { it.joinedAt }

                    if (myMemberSnap.exists) {
                        delete(myMemberRef)
                    }

                    if (!roomSnap.exists) {
                        false
                    } else if (survivingMembers.isEmpty()) {
                        delete(roomRef)
                        true
                    } else {
                        val room = parseRoomDoc(roomSnap)
                        if (room == null) {
                            delete(roomRef)
                            true
                        } else {
                            val nextHostId = if (room.hostId == uid) {
                                survivingMembers.first().uid
                            } else {
                                room.hostId
                            }
                            updateFields(roomRef) {
                                "hostId" to nextHostId
                                "participantCount" to survivingMembers.size
                                "updatedAt" to now
                            }
                            false
                        }
                    }
                }

                if (shouldCleanEmpty) {
                    // Best-effort sweep of any lingering member docs if a concurrent join occurred.
                    runCatching {
                        val leftover = membersColRef(code).get()
                        if (leftover.documents.isNotEmpty() && !roomRef.get().exists) {
                            val batch = firestore.batch()
                            leftover.documents.forEach { batch.delete(it.reference) }
                            batch.commit()
                        }
                    }
                }
            }.onFailure {
                // Fallback: ensure our own member doc is removed even if transaction could not complete.
                runCatching { membersColRef(code).document(uid).delete() }
            }
            scheduleStaleRoomsCleanupIfNeeded(Clock.System.now().toEpochMilliseconds())
        }
        return Result.success(Unit)
    }

    private suspend fun deleteRoomCompletely(code: String) {
        runCatching {
            val membersSnap = membersColRef(code).get()
            val batch = firestore.batch()
            membersSnap.documents.forEach { memberDoc ->
                batch.delete(memberDoc.reference)
            }
            batch.delete(roomDocRef(code))
            batch.commit()
        }.onFailure {
            // Fallback in case batch fails partially.
            runCatching {
                val membersSnap = membersColRef(code).get()
                membersSnap.documents.forEach { memberDoc ->
                    runCatching { memberDoc.reference.delete() }
                }
                roomDocRef(code).delete()
            }
        }
    }

    private fun scheduleStaleRoomsCleanupIfNeeded(now: Long) {
        val currentUid = auth.currentUser?.uid ?: return
        if ((now - lastStaleCleanupAtMs) < STALE_CLEANUP_COOLDOWN_MS) return
        lastStaleCleanupAtMs = now

        cleanupScope.launch {
            runCatching {
                val cutoffMs = now - PartyConstants.ROOM_TTL_MS
                val hostedRoomsSnap = firestore.collection(COLLECTION_PARTY_ROOMS)
                    .where { "hostId" equalTo currentUid }
                    .limit(STALE_CLEANUP_BATCH_LIMIT)
                    .get()

                hostedRoomsSnap.documents
                    .filter { doc ->
                        val status = runCatching { doc.get<String>("status") }.getOrNull()
                        val updatedAt = readOptionalLong(doc, "updatedAt") ?: 0L
                        status == PartyRoomStatus.CLOSED.name || (updatedAt in 1L until cutoffMs)
                    }
                    .forEach { staleDoc ->
                        deleteRoomCompletely(staleDoc.id)
                    }
            }
        }
    }

    private fun parseRoomDoc(doc: DocumentSnapshot): PartyRoom? {
        val rawDto = runCatching { doc.data<PartyRoomDto>() }.getOrNull()
        val roomCode = rawDto?.roomCode?.takeIf { it.isNotBlank() }
            ?: runCatching { doc.get<String>("roomCode") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: doc.id

        val hostId = rawDto?.hostId?.takeIf { it.isNotBlank() }
            ?: runCatching { doc.get<String>("hostId") }.getOrNull().orEmpty()
        if (hostId.isBlank()) return null

        val statusRaw = rawDto?.status?.takeIf { it.isNotBlank() }
            ?: runCatching { doc.get<String>("status") }.getOrNull()
            ?: PartyRoomStatus.LOBBY.name
        val status = runCatching { PartyRoomStatus.valueOf(statusRaw) }.getOrDefault(PartyRoomStatus.LOBBY)

        val mediaTypeIndex = rawDto?.mediaTypeIndex
            ?: readOptionalInt(doc, "mediaTypeIndex")
            ?: 0

        val genreIds = rawDto?.genreIds?.takeIf { it.isNotEmpty() }
            ?: readOptionalIntList(doc, "genreIds")

        val deckSize = (rawDto?.deckSize ?: readOptionalInt(doc, "deckSize") ?: PartyConstants.DEFAULT_DECK_SIZE)
            .coerceIn(5, 30)

        val roundNumber = (rawDto?.roundNumber ?: readOptionalInt(doc, "roundNumber") ?: 1)
            .coerceAtLeast(1)

        val deckJson = rawDto?.deckJson?.takeIf { it.isNotBlank() }
            ?: runCatching { doc.get<String>("deckJson") }.getOrNull()
            ?: "[]"
        val deck = decodeDeck(deckJson)

        val winnerMediaKey = (rawDto?.winnerMediaKey
            ?: runCatching { doc.get<String>("winnerMediaKey") }.getOrNull())
            ?.takeIf { it.isNotBlank() }

        val winnerMatchedAt = (rawDto?.winnerMatchedAt
            ?: runCatching { doc.get<Long>("winnerMatchedAt") }.getOrNull())
            ?.takeIf { it > 0L }

        val createdAt = rawDto?.createdAt?.takeIf { it > 0L }
            ?: runCatching { doc.get<Long>("createdAt") }.getOrNull()
            ?: 0L

        val updatedAt = rawDto?.updatedAt?.takeIf { it > 0L }
            ?: runCatching { doc.get<Long>("updatedAt") }.getOrNull()
            ?: createdAt

        return PartyRoom(
            roomCode = roomCode,
            hostId = hostId,
            status = status,
            mediaTypeIndex = mediaTypeIndex,
            genreIds = genreIds,
            deckSize = deckSize,
            roundNumber = roundNumber,
            deck = deck,
            winnerMediaKey = winnerMediaKey,
            winnerMatchedAt = winnerMatchedAt,
            createdAt = createdAt,
            updatedAt = updatedAt
        )
    }

    private fun parseMemberDoc(doc: DocumentSnapshot): PartyParticipant? {
        val rawDto = runCatching { doc.data<PartyMemberDto>() }.getOrNull()
        val uid = rawDto?.uid?.takeIf { it.isNotBlank() }
            ?: runCatching { doc.get<String>("uid") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: doc.id
        if (uid.isBlank()) return null

        val username = rawDto?.username?.takeIf { it.isNotBlank() }
            ?: runCatching { doc.get<String>("username") }.getOrNull()?.takeIf { it.isNotBlank() }
            ?: "Player"

        val avatarUrl = rawDto?.avatarUrl
            ?: runCatching { doc.get<String>("avatarUrl") }.getOrNull()
            ?: ""

        val joinedAt = rawDto?.joinedAt?.takeIf { it > 0L }
            ?: runCatching { doc.get<Long>("joinedAt") }.getOrNull()
            ?: 0L

        val voteRound = rawDto?.voteRound
            ?: readOptionalInt(doc, "voteRound")
            ?: 0

        val likedKeys = rawDto?.likedMediaKeys
            ?: runCatching { doc.get<List<String>>("likedMediaKeys") }.getOrNull()
            ?: emptyList()

        val swipedCount = rawDto?.swipedCount
            ?: readOptionalInt(doc, "swipedCount")
            ?: 0

        val isFinished = rawDto?.isFinished
            ?: runCatching { doc.get<Boolean>("isFinished") }.getOrNull()
            ?: false

        val updatedAt = rawDto?.updatedAt?.takeIf { it > 0L }
            ?: runCatching { doc.get<Long>("updatedAt") }.getOrNull()
            ?: joinedAt

        return PartyParticipant(
            uid = uid,
            username = username,
            avatarUrl = avatarUrl,
            joinedAt = joinedAt,
            voteRound = voteRound,
            likedMediaKeys = likedKeys.toSet(),
            swipedCount = swipedCount,
            isFinished = isFinished,
            updatedAt = updatedAt
        )
    }

    private fun decodeDeck(deckJson: String): List<PartyDeckItem> {
        if (deckJson.isBlank() || deckJson == "[]") return emptyList()
        return runCatching {
            compactJson.decodeFromString<List<PartyDeckItemDto>>(deckJson).map { dto ->
                val resolvedType = runCatching { MediaType.valueOf(dto.mediaType) }
                    .getOrDefault(if (dto.isMovie) MediaType.MOVIE else MediaType.SERIAL)
                PartyDeckItem(
                    id = dto.id,
                    title = dto.title,
                    posterUrl = dto.posterUrl,
                    tmdbRating = dto.tmdbRating,
                    formattedTmdbRating = dto.formattedTmdbRating,
                    omniRating = dto.omniRating,
                    formattedOmniRating = dto.formattedOmniRating,
                    overview = dto.overview,
                    releaseYear = dto.releaseYear,
                    genreIds = dto.genreIds,
                    isMovie = dto.isMovie,
                    mediaType = resolvedType
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun readOptionalInt(doc: DocumentSnapshot, field: String): Int? {
        return runCatching { doc.get<Int>(field) }.getOrNull()
            ?: runCatching { doc.get<Long>(field).toInt() }.getOrNull()
    }

    private fun readOptionalLong(doc: DocumentSnapshot, field: String): Long? {
        return runCatching { doc.get<Long>(field) }.getOrNull()
            ?: runCatching { doc.get<Int>(field).toLong() }.getOrNull()
    }

    private fun readOptionalIntList(doc: DocumentSnapshot, field: String): List<Int> {
        return runCatching { doc.get<List<Int>>(field) }.getOrNull()
            ?: runCatching { doc.get<List<Long>>(field).map { it.toInt() } }.getOrNull()
            ?: emptyList()
    }

    private fun mapUnexpectedException(e: Exception): PartyDomainException {
        if (e is PartyDomainException) return e
        val msg = e.message?.lowercase().orEmpty()
        val code = when {
            msg.contains("network") || msg.contains("timeout") || msg.contains("unavailable") || msg.contains("offline") ->
                PartyErrorCode.NETWORK_ERROR
            else -> PartyErrorCode.UNKNOWN
        }
        return PartyDomainException(code, e.message ?: code.name)
    }
}
