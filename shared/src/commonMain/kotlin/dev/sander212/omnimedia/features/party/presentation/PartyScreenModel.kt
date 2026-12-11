package dev.sander212.omnimedia.features.party.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverFilters
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverRatingSource
import dev.sander212.omnimedia.features.discover.domain.usecase.GetDiscoverCandidatesUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SendPartyInviteUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.AddMediaToListUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.GetLibraryItemsUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.party.domain.engine.PartyMatchEngine
import dev.sander212.omnimedia.features.party.domain.model.PartyConstants
import dev.sander212.omnimedia.features.party.domain.model.PartyDeckItem
import dev.sander212.omnimedia.features.party.domain.model.PartyDomainException
import dev.sander212.omnimedia.features.party.domain.model.PartyErrorCode
import dev.sander212.omnimedia.features.party.domain.model.PartyParticipant
import dev.sander212.omnimedia.features.party.domain.model.PartyRoom
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomCodeFormatter
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomStatus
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
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.search.presentation.GenreUiModel
import dev.sander212.omnimedia.features.user.domain.usecase.GetUserProfileUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.random.Random

class PartyScreenModel(
    private val createPartyRoomUseCase: CreatePartyRoomUseCase,
    private val joinPartyRoomUseCase: JoinPartyRoomUseCase,
    private val observePartyRoomUseCase: ObservePartyRoomUseCase,
    private val observePartyParticipantsUseCase: ObservePartyParticipantsUseCase,
    private val updatePartyPreferencesUseCase: UpdatePartyPreferencesUseCase,
    private val startPartySwipingUseCase: StartPartySwipingUseCase,
    private val syncPartyVoteStateUseCase: SyncPartyVoteStateUseCase,
    private val lockPartyWinnerUseCase: LockPartyWinnerUseCase,
    private val finalizePartyResultsUseCase: FinalizePartyResultsUseCase,
    private val returnPartyToLobbyUseCase: ReturnPartyToLobbyUseCase,
    private val leavePartyRoomUseCase: LeavePartyRoomUseCase,
    private val sendPartyInviteUseCase: SendPartyInviteUseCase,
    private val getDiscoverCandidatesUseCase: GetDiscoverCandidatesUseCase,
    private val getUserProfileUseCase: GetUserProfileUseCase,
    private val getLibraryItemsUseCase: GetLibraryItemsUseCase,
    private val addMediaToListUseCase: AddMediaToListUseCase,
    private val reviewRepository: ReviewRepository
) : StateScreenModel<PartyState>(
    PartyState(currentUserId = Firebase.auth.currentUser?.uid.orEmpty())
) {
    private val animeExcludedGenreIds = setOf(16, 99, 37)

    private var didInit = false
    private var roomObserveJob: Job? = null
    private var prefsSyncJob: Job? = null
    private var voteSyncJob: Job? = null
    private var startDeckJob: Job? = null

    private var activeRoomCode: String? = null
    private var activeRoundNumber: Int = 0
    private var lastLockedWinnerRound: Int = 0
    private var lastFinalizedResultsRound: Int = 0
    private var hasExplicitlyLeftRoom: Boolean = false
    private val seenMediaKeysInRoom = mutableSetOf<String>()

    init {
        loadUserFavoriteGenres()
        observeUserLibrary()
    }

    private fun genresForCategory(mediaTypeIndex: Int): List<GenreUiModel> {
        return when (mediaTypeIndex) {
            3 -> PartyMasterGenres.filterNot { it.id in animeExcludedGenreIds }
            else -> PartyMasterGenres
        }
    }

    private fun loadUserFavoriteGenres() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        screenModelScope.launch {
            getUserProfileUseCase(uid).onSuccess { profile ->
                val validIds = PartyMasterGenres.map { it.id }.toSet()
                val favs = profile.favoriteGenres.filter { it in validIds }.take(PartyConstants.MAX_GENRES)
                mutableState.update { it.copy(profileFavoriteGenres = favs) }
            }
        }
    }

    private fun observeUserLibrary() {
        val uid = Firebase.auth.currentUser?.uid ?: return
        screenModelScope.launch {
            getLibraryItemsUseCase(uid)
                .catch { /* ignore on sign out */ }
                .collectLatest { items ->
                    val planKeys = items
                        .filter { it.listType == LibraryListType.PLAN_TO_WATCH }
                        .map { it.canonicalKey }
                        .toSet()
                    mutableState.update { it.copy(addedToPlanKeys = planKeys) }
                }
        }
    }

    fun onEvent(event: PartyEvent) {
        when (event) {
            is PartyEvent.OnInit -> {
                if (didInit) return
                didInit = true
                val uid = Firebase.auth.currentUser?.uid.orEmpty()
                mutableState.update { it.copy(currentUserId = uid) }
                val initialCode = event.initialRoomCode?.let { PartyRoomCodeFormatter.normalize(it) }
                if (!initialCode.isNullOrBlank()) {
                    mutableState.update {
                        it.copy(joinCodeInput = PartyRoomCodeFormatter.formatDisplay(initialCode))
                    }
                    joinRoomByCode(initialCode)
                }
            }

            is PartyEvent.OnJoinCodeChanged -> {
                val clean = PartyRoomCodeFormatter.normalize(event.rawInput)
                val formatted = PartyRoomCodeFormatter.formatDisplay(clean)
                mutableState.update {
                    it.copy(
                        joinCodeInput = formatted,
                        errorCode = if (it.errorCode == PartyErrorCode.INVALID_CODE || it.errorCode == PartyErrorCode.ROOM_NOT_FOUND) null else it.errorCode
                    )
                }
            }

            PartyEvent.OnCreateRoom -> createRoom()

            PartyEvent.OnJoinRoomClicked -> {
                val clean = PartyRoomCodeFormatter.normalize(state.value.joinCodeInput)
                if (!PartyRoomCodeFormatter.isValidCode(clean)) {
                    mutableState.update { it.copy(errorCode = PartyErrorCode.INVALID_CODE) }
                } else {
                    joinRoomByCode(clean)
                }
            }

            PartyEvent.OnDismissError -> {
                mutableState.update { it.copy(errorCode = null, roomClosedNotice = false) }
            }

            is PartyEvent.OnMediaTypeSelected -> updateHostPreferences(mediaTypeIndex = event.index)
            is PartyEvent.OnToggleGenre -> toggleHostGenre(event.genreId)
            is PartyEvent.OnRemoveGenre -> removeHostGenre(event.genreId)
            PartyEvent.OnApplyProfileGenres -> applyProfileGenres()
            is PartyEvent.OnDeckSizeSelected -> updateHostPreferences(deckSize = event.deckSize)

            is PartyEvent.OnSetGenrePickerOpen -> {
                mutableState.update { it.copy(isGenrePickerOpen = event.open) }
            }

            is PartyEvent.OnSetInviteSheetOpen -> {
                mutableState.update { it.copy(isInviteSheetOpen = event.open) }
            }

            is PartyEvent.OnInviteFriend -> inviteFriend(event.friendUid)

            PartyEvent.OnStartSwiping -> startOrRestartRound(incrementRound = false)
            PartyEvent.OnQuickRematch -> startOrRestartRound(incrementRound = true)
            PartyEvent.OnBackToLobby -> returnToLobby()

            PartyEvent.OnSwipeRight -> handleSwipe(isLike = true)
            PartyEvent.OnSwipeLeft -> handleSwipe(isLike = false)
            PartyEvent.OnFinishEarlyAsHost -> finishEarlyAsHost()

            PartyEvent.OnPickRandomTieWinner -> pickRandomTieWinner()
            is PartyEvent.OnAddToPlanToWatch -> addToPlanToWatch(event.item)

            is PartyEvent.OnSetLeaveConfirmVisible -> {
                mutableState.update { it.copy(isLeaveConfirmVisible = event.visible) }
            }

            PartyEvent.OnConfirmLeaveRoom -> leaveActiveRoom(resetToEntry = true)
        }
    }

    private fun createRoom() {
        val current = state.value
        if (current.isCreatingRoom || current.isJoiningRoom) return

        mutableState.update { it.copy(isCreatingRoom = true, errorCode = null, roomClosedNotice = false) }
        screenModelScope.launch {
            val initialGenres = current.profileFavoriteGenres.take(2)
            createPartyRoomUseCase(
                initialMediaTypeIndex = 1, // Default to Movies (matches mockup & most popular choice)
                initialGenreIds = initialGenres,
                deckSize = PartyConstants.DEFAULT_DECK_SIZE
            ).onSuccess { createdRoom ->
                hasExplicitlyLeftRoom = false
                seenMediaKeysInRoom.clear()
                activeRoundNumber = 0
                lastLockedWinnerRound = 0
                lastFinalizedResultsRound = 0
                mutableState.update {
                    it.copy(
                        isCreatingRoom = false,
                        room = createdRoom,
                        participants = emptyList(),
                        availableGenres = genresForCategory(createdRoom.mediaTypeIndex),
                        stage = PartyStage.LOBBY,
                        invitedUserIds = emptySet(),
                        errorCode = null,
                        roomClosedNotice = false
                    )
                }
                startObservingRoom(createdRoom.roomCode)
            }.onFailure { err ->
                mutableState.update {
                    it.copy(
                        isCreatingRoom = false,
                        errorCode = resolveErrorCode(err)
                    )
                }
            }
        }
    }

    private fun joinRoomByCode(code: String) {
        val current = state.value
        if (current.isCreatingRoom || current.isJoiningRoom) return

        mutableState.update { it.copy(isJoiningRoom = true, errorCode = null, roomClosedNotice = false) }
        screenModelScope.launch {
            joinPartyRoomUseCase(code)
                .onSuccess { joinedRoom ->
                    hasExplicitlyLeftRoom = false
                    seenMediaKeysInRoom.clear()
                    activeRoundNumber = 0
                    lastLockedWinnerRound = 0
                    lastFinalizedResultsRound = 0
                    val initialStage = when (joinedRoom.status) {
                        PartyRoomStatus.LOBBY -> PartyStage.LOBBY
                        PartyRoomStatus.SWIPING -> PartyStage.SWIPING
                        PartyRoomStatus.MATCHED_UNANIMOUS -> PartyStage.MATCHED_UNANIMOUS
                        PartyRoomStatus.RESULTS -> PartyStage.RESULTS
                        PartyRoomStatus.CLOSED -> PartyStage.ENTRY
                    }
                    mutableState.update {
                        it.copy(
                            isJoiningRoom = false,
                            room = joinedRoom,
                            participants = emptyList(),
                            availableGenres = genresForCategory(joinedRoom.mediaTypeIndex),
                            stage = initialStage,
                            invitedUserIds = emptySet(),
                            errorCode = null,
                            roomClosedNotice = false
                        )
                    }
                    startObservingRoom(joinedRoom.roomCode)
                }
                .onFailure { err ->
                    mutableState.update {
                        it.copy(
                            isJoiningRoom = false,
                            errorCode = resolveErrorCode(err)
                        )
                    }
                }
        }
    }

    private fun startObservingRoom(roomCode: String) {
        roomObserveJob?.cancel()
        activeRoomCode = roomCode

        roomObserveJob = screenModelScope.launch {
            combine(
                observePartyRoomUseCase(roomCode),
                observePartyParticipantsUseCase(roomCode)
            ) { room, participants ->
                room to participants
            }
                .catch { err ->
                    if (!hasExplicitlyLeftRoom) {
                        mutableState.update {
                            it.copy(
                                isStartingRound = false,
                                errorCode = resolveErrorCode(err)
                            )
                        }
                    }
                }
                .collectLatest { (rawRoom, participants) ->
                    if (hasExplicitlyLeftRoom) return@collectLatest

                    if (rawRoom == null || rawRoom.status == PartyRoomStatus.CLOSED) {
                        roomObserveJob?.cancel()
                        activeRoomCode = null
                        mutableState.update {
                            it.copy(
                                stage = PartyStage.ENTRY,
                                room = null,
                                participants = emptyList(),
                                isStartingRound = false,
                                isInviteSheetOpen = false,
                                isGenrePickerOpen = false,
                                isLeaveConfirmVisible = false,
                                roomClosedNotice = true
                            )
                        }
                        return@collectLatest
                    }

                    val currentState = state.value
                    val myUid = currentState.currentUserId
                    // Preserve in-flight local host preference edits while debounce sync is pending
                    val room = if (
                        prefsSyncJob?.isActive == true &&
                        rawRoom.status == PartyRoomStatus.LOBBY &&
                        rawRoom.hostId == myUid &&
                        currentState.room != null
                    ) {
                        rawRoom.copy(
                            mediaTypeIndex = currentState.room.mediaTypeIndex,
                            genreIds = currentState.room.genreIds,
                            deckSize = currentState.room.deckSize
                        )
                    } else {
                        rawRoom
                    }
                    val myRemoteMember = participants.firstOrNull { it.uid == myUid }

                // Detect a brand-new round transition and reset local swipe progress
                var nextLocalIndex = currentState.localCardIndex
                var nextLocalLikes = currentState.localLikedKeys
                var nextLocalFinished = currentState.localFinished
                var nextHighlight = currentState.highlightedTieWinnerKey

                if (room.status == PartyRoomStatus.SWIPING && activeRoundNumber != room.roundNumber) {
                    activeRoundNumber = room.roundNumber
                    nextHighlight = null
                    if (myRemoteMember != null && myRemoteMember.voteRound == room.roundNumber) {
                        nextLocalIndex = myRemoteMember.swipedCount.coerceIn(0, room.deck.size)
                        nextLocalLikes = myRemoteMember.likedMediaKeys
                        nextLocalFinished = myRemoteMember.isFinished || nextLocalIndex >= room.deck.size
                    } else {
                        nextLocalIndex = 0
                        nextLocalLikes = emptySet()
                        nextLocalFinished = false
                    }
                } else if (room.status == PartyRoomStatus.LOBBY) {
                    nextLocalIndex = 0
                    nextLocalLikes = emptySet()
                    nextLocalFinished = false
                    nextHighlight = null
                }

                // Merge our optimistic local vote state with remote participants for zero-lag evaluation
                val effectiveParticipants = if (room.status == PartyRoomStatus.SWIPING && myUid.isNotBlank()) {
                    mergeLocalVoteIntoParticipants(
                        participants = participants,
                        myUid = myUid,
                        roundNumber = room.roundNumber,
                        localLikes = nextLocalLikes,
                        localSwipedCount = nextLocalIndex,
                        localFinished = nextLocalFinished
                    )
                } else {
                    participants
                }

                val evaluation = PartyMatchEngine.evaluate(room, effectiveParticipants)

                val resolvedStage = when {
                    room.status == PartyRoomStatus.LOBBY -> PartyStage.LOBBY
                    room.status == PartyRoomStatus.MATCHED_UNANIMOUS -> PartyStage.MATCHED_UNANIMOUS
                    evaluation.unanimousWinner != null -> PartyStage.MATCHED_UNANIMOUS
                    room.status == PartyRoomStatus.RESULTS -> PartyStage.RESULTS
                    evaluation.allParticipantsFinished && room.deck.isNotEmpty() -> PartyStage.RESULTS
                    room.status == PartyRoomStatus.SWIPING && (nextLocalFinished || nextLocalIndex >= room.deck.size) && room.deck.isNotEmpty() ->
                        PartyStage.WAITING_OTHERS
                    room.status == PartyRoomStatus.SWIPING -> PartyStage.SWIPING
                    else -> PartyStage.LOBBY
                }

                // Persist unanimous match or results transition once when detected
                if (room.status == PartyRoomStatus.SWIPING) {
                    val detectedWinner = evaluation.unanimousWinner
                    if (detectedWinner != null && lastLockedWinnerRound != room.roundNumber) {
                        lockWinnerWithRetry(room.roomCode, room.roundNumber, detectedWinner.mediaKey)
                    } else if (
                        detectedWinner == null &&
                        evaluation.allParticipantsFinished &&
                        room.deck.isNotEmpty() &&
                        lastFinalizedResultsRound != room.roundNumber
                    ) {
                        if (room.hostId == myUid || nextLocalFinished) {
                            finalizeResultsWithRetry(room.roomCode, room.roundNumber)
                        }
                    }
                }

                mutableState.update { state ->
                    state.copy(
                        room = room,
                        participants = effectiveParticipants,
                        evaluation = evaluation,
                        availableGenres = genresForCategory(room.mediaTypeIndex),
                        stage = resolvedStage,
                        localCardIndex = nextLocalIndex,
                        localLikedKeys = nextLocalLikes,
                        localFinished = nextLocalFinished,
                        highlightedTieWinnerKey = nextHighlight,
                        isStartingRound = if (room.status == PartyRoomStatus.SWIPING) false else state.isStartingRound
                    )
                }
            }
        }
    }

    private fun mergeLocalVoteIntoParticipants(
        participants: List<PartyParticipant>,
        myUid: String,
        roundNumber: Int,
        localLikes: Set<String>,
        localSwipedCount: Int,
        localFinished: Boolean
    ): List<PartyParticipant> {
        return participants.map { member ->
            if (member.uid == myUid) {
                val remoteLikes = member.likesForRound(roundNumber)
                val remoteSwiped = member.swipedForRound(roundNumber)
                val remoteFinished = member.isFinishedForRound(roundNumber)
                member.copy(
                    voteRound = roundNumber,
                    likedMediaKeys = remoteLikes + localLikes,
                    swipedCount = maxOf(remoteSwiped, localSwipedCount),
                    isFinished = remoteFinished || localFinished
                )
            } else {
                member
            }
        }
    }

    private fun updateHostPreferences(
        mediaTypeIndex: Int? = null,
        genreIds: List<Int>? = null,
        deckSize: Int? = null
    ) {
        val current = state.value
        val room = current.room ?: return
        if (!current.isHost || room.status != PartyRoomStatus.LOBBY) return

        val nextMediaType = (mediaTypeIndex ?: room.mediaTypeIndex).coerceIn(0, 3)
        val allowedIds = genresForCategory(nextMediaType).map { it.id }.toSet()
        val nextGenres = (genreIds ?: room.genreIds)
            .filter { it in allowedIds }
            .distinct()
            .take(PartyConstants.MAX_GENRES)
        val nextDeckSize = (deckSize ?: room.deckSize).coerceIn(10, 30)

        val optimisticRoom = room.copy(
            mediaTypeIndex = nextMediaType,
            genreIds = nextGenres,
            deckSize = nextDeckSize
        )
        mutableState.update {
            it.copy(
                room = optimisticRoom,
                availableGenres = genresForCategory(nextMediaType)
            )
        }

        prefsSyncJob?.cancel()
        prefsSyncJob = screenModelScope.launch {
            delay(180L)
            updatePartyPreferencesUseCase(
                roomCode = room.roomCode,
                mediaTypeIndex = nextMediaType,
                genreIds = nextGenres,
                deckSize = nextDeckSize
            )
        }
    }

    private fun toggleHostGenre(genreId: Int) {
        val room = state.value.room ?: return
        if (!state.value.isHost) return
        val currentGenres = room.genreIds.toMutableList()
        if (genreId in currentGenres) {
            currentGenres.remove(genreId)
        } else if (currentGenres.size < PartyConstants.MAX_GENRES) {
            currentGenres.add(genreId)
        }
        updateHostPreferences(genreIds = currentGenres)
    }

    private fun removeHostGenre(genreId: Int) {
        val room = state.value.room ?: return
        if (!state.value.isHost) return
        updateHostPreferences(genreIds = room.genreIds.filterNot { it == genreId })
    }

    private fun applyProfileGenres() {
        val current = state.value
        val room = current.room ?: return
        if (!current.isHost) return
        val allowed = genresForCategory(room.mediaTypeIndex).map { it.id }.toSet()
        val favs = current.profileFavoriteGenres.filter { it in allowed }.take(PartyConstants.MAX_GENRES)
        updateHostPreferences(genreIds = favs)
    }

    private fun inviteFriend(friendUid: String) {
        val current = state.value
        val room = current.room ?: return
        if (friendUid.isBlank() || friendUid in current.invitedUserIds || friendUid in current.participantUids) return

        mutableState.update { it.copy(invitedUserIds = it.invitedUserIds + friendUid) }
        screenModelScope.launch {
            sendPartyInviteUseCase(
                recipientUserId = friendUid,
                roomCode = room.roomCode,
                mediaTypeIndex = room.mediaTypeIndex,
                genreIds = room.genreIds
            ).onFailure { err ->
                mutableState.update {
                    it.copy(
                        invitedUserIds = it.invitedUserIds - friendUid,
                        errorCode = resolveErrorCode(err)
                    )
                }
            }
        }
    }

    private fun startOrRestartRound(incrementRound: Boolean) {
        val current = state.value
        val room = current.room ?: return
        if (!current.isHost || current.isStartingRound) return

        startDeckJob?.cancel()
        prefsSyncJob?.cancel()
        mutableState.update { it.copy(isStartingRound = true, errorCode = null) }

        startDeckJob = screenModelScope.launch {
            if (reviewRepository.mediaRatingsFlow.value.isEmpty()) {
                runCatching { reviewRepository.refreshAllRatings() }
            }

            val targetSize = room.deckSize.coerceIn(10, 25)
            val deckItems = fetchOptimizedPartyDeck(
                mediaTypeIndex = room.mediaTypeIndex,
                genreIds = room.genreIds.toSet(),
                targetSize = targetSize
            )

            if (deckItems.isEmpty()) {
                mutableState.update {
                    it.copy(
                        isStartingRound = false,
                        errorCode = PartyErrorCode.DECK_EMPTY
                    )
                }
                return@launch
            }

            deckItems.forEach { seenMediaKeysInRoom.add(it.mediaKey) }

            val nextRound = if (incrementRound || room.deck.isNotEmpty()) {
                room.roundNumber + 1
            } else {
                room.roundNumber
            }

            startPartySwipingUseCase(
                roomCode = room.roomCode,
                roundNumber = nextRound,
                deck = deckItems,
                mediaTypeIndex = room.mediaTypeIndex,
                genreIds = room.genreIds,
                deckSize = room.deckSize
            ).onFailure { err ->
                mutableState.update {
                    it.copy(
                        isStartingRound = false,
                        errorCode = resolveErrorCode(err)
                    )
                }
            }
        }
    }

    /**
     * Fetches the shared party deck ONCE on the host device using minimal TMDb requests
     * (1–2 pages max, stopping immediately once [targetSize] unique items are gathered).
     */
    private suspend fun fetchOptimizedPartyDeck(
        mediaTypeIndex: Int,
        genreIds: Set<Int>,
        targetSize: Int
    ): List<PartyDeckItem> {
        val omniRatings = reviewRepository.mediaRatingsFlow.value
        val pagePool = (1..5).shuffled()
        val accumulated = linkedMapOf<String, PartyDeckItem>()

        suspend fun pullPages(minRating: Double, maxAttempts: Int) {
            val filters = DiscoverFilters(
                categoryIndex = mediaTypeIndex,
                genres = genreIds,
                ratingSource = DiscoverRatingSource.TMDB,
                minRating = minRating,
                excludeLibraryItems = false
            )
            var attempts = 0
            for (page in pagePool) {
                if (accumulated.size >= targetSize || attempts >= maxAttempts) break
                attempts++
                getDiscoverCandidatesUseCase(
                    filters = filters,
                    page = page,
                    omniRatingsMap = omniRatings
                ).onSuccess { candidates ->
                    for (card in candidates) {
                        val key = card.mediaKey
                        if (key !in accumulated && key !in seenMediaKeysInRoom) {
                            accumulated[key] = PartyDeckItem.fromDiscoverCard(card)
                            if (accumulated.size >= targetSize) break
                        }
                    }
                }
            }
        }

        // Pass 1: high-quality popular picks (rating >= 6.0), max 2 page calls
        pullPages(minRating = 6.0, maxAttempts = 2)

        // Pass 2: if niche genre/category yielded too few, relax rating threshold (1 extra call)
        if (accumulated.size < targetSize) {
            pullPages(minRating = 0.0, maxAttempts = 1)
        }

        // Pass 3: if user played many rounds and exhausted unseen items, allow repeats once
        if (accumulated.isEmpty() && seenMediaKeysInRoom.isNotEmpty()) {
            seenMediaKeysInRoom.clear()
            pullPages(minRating = 0.0, maxAttempts = 1)
        }

        return accumulated.values.toList().shuffled().take(targetSize)
    }

    private fun handleSwipe(isLike: Boolean) {
        val current = state.value
        val room = current.room ?: return
        if (current.stage != PartyStage.SWIPING) return
        val card = current.currentCard ?: return

        val nextLikes = if (isLike) current.localLikedKeys + card.mediaKey else current.localLikedKeys
        val nextIndex = current.localCardIndex + 1
        val nextFinished = nextIndex >= room.deck.size

        val optimisticParticipants = mergeLocalVoteIntoParticipants(
            participants = current.participants,
            myUid = current.currentUserId,
            roundNumber = room.roundNumber,
            localLikes = nextLikes,
            localSwipedCount = nextIndex,
            localFinished = nextFinished
        )
        val evaluation = PartyMatchEngine.evaluate(room, optimisticParticipants)
        val instantWinner = evaluation.unanimousWinner

        val nextStage = when {
            instantWinner != null -> PartyStage.MATCHED_UNANIMOUS
            evaluation.allParticipantsFinished -> PartyStage.RESULTS
            nextFinished -> PartyStage.WAITING_OTHERS
            else -> PartyStage.SWIPING
        }

        mutableState.update {
            it.copy(
                localCardIndex = nextIndex,
                localLikedKeys = nextLikes,
                localFinished = nextFinished,
                participants = optimisticParticipants,
                evaluation = evaluation,
                stage = nextStage
            )
        }

        // Smart Firebase write optimization:
        // - LEFT swipe while not finished: 0 writes (cannot trigger a match!)
        // - Unanimous match OR deck finished: flush IMMEDIATELY
        // - Regular RIGHT swipe: coalesce rapid likes within 220ms
        when {
            instantWinner != null -> {
                voteSyncJob?.cancel()
                val roundToLock = room.roundNumber
                screenModelScope.launch {
                    val syncOk = syncVoteWithRetry(
                        roomCode = room.roomCode,
                        roundNumber = roundToLock,
                        likedMediaKeys = nextLikes.toList(),
                        swipedCount = nextIndex,
                        isFinished = nextFinished
                    )
                    if (!syncOk) {
                        mutableState.update { it.copy(errorCode = PartyErrorCode.NETWORK_ERROR) }
                    }
                    if (lastLockedWinnerRound != roundToLock) {
                        lockWinnerWithRetry(room.roomCode, roundToLock, instantWinner.mediaKey)
                    }
                }
            }

            nextFinished -> {
                voteSyncJob?.cancel()
                val roundNum = room.roundNumber
                val shouldFinalize = evaluation.allParticipantsFinished && lastFinalizedResultsRound != roundNum
                screenModelScope.launch {
                    val syncOk = syncVoteWithRetry(
                        roomCode = room.roomCode,
                        roundNumber = roundNum,
                        likedMediaKeys = nextLikes.toList(),
                        swipedCount = nextIndex,
                        isFinished = true
                    )
                    if (!syncOk) {
                        mutableState.update { it.copy(errorCode = PartyErrorCode.NETWORK_ERROR) }
                    } else if (shouldFinalize) {
                        finalizeResultsWithRetry(room.roomCode, roundNum)
                    }
                }
            }

            isLike -> {
                voteSyncJob?.cancel()
                val roundNum = room.roundNumber
                voteSyncJob = screenModelScope.launch {
                    delay(220L)
                    syncVoteWithRetry(
                        roomCode = room.roomCode,
                        roundNumber = roundNum,
                        likedMediaKeys = nextLikes.toList(),
                        swipedCount = nextIndex,
                        isFinished = false
                    )
                }
            }
        }
    }

    private suspend fun syncVoteWithRetry(
        roomCode: String,
        roundNumber: Int,
        likedMediaKeys: List<String>,
        swipedCount: Int,
        isFinished: Boolean
    ): Boolean {
        val backoffDelays = listOf(0L, 400L, 1_000L)
        for (waitMs in backoffDelays) {
            if (waitMs > 0L) delay(waitMs)
            val result = syncPartyVoteStateUseCase(
                roomCode = roomCode,
                roundNumber = roundNumber,
                likedMediaKeys = likedMediaKeys,
                swipedCount = swipedCount,
                isFinished = isFinished
            )
            if (result.isSuccess) return true
        }
        return false
    }

    private fun lockWinnerWithRetry(roomCode: String, roundNumber: Int, winnerMediaKey: String) {
        if (lastLockedWinnerRound == roundNumber) return
        lastLockedWinnerRound = roundNumber
        screenModelScope.launch {
            val backoffDelays = listOf(0L, 400L, 1_000L)
            var lastError: Throwable? = null
            for (waitMs in backoffDelays) {
                if (waitMs > 0L) delay(waitMs)
                val result = lockPartyWinnerUseCase(roomCode, winnerMediaKey)
                if (result.isSuccess) return@launch
                lastError = result.exceptionOrNull()
            }
            if (lastLockedWinnerRound == roundNumber) {
                lastLockedWinnerRound = 0
            }
            lastError?.let { err ->
                mutableState.update { it.copy(errorCode = resolveErrorCode(err)) }
            }
        }
    }

    private fun finalizeResultsWithRetry(roomCode: String, roundNumber: Int) {
        if (lastFinalizedResultsRound == roundNumber) return
        lastFinalizedResultsRound = roundNumber
        screenModelScope.launch {
            val backoffDelays = listOf(0L, 400L, 1_000L)
            var lastError: Throwable? = null
            for (waitMs in backoffDelays) {
                if (waitMs > 0L) delay(waitMs)
                val result = finalizePartyResultsUseCase(roomCode)
                if (result.isSuccess) return@launch
                lastError = result.exceptionOrNull()
            }
            if (lastFinalizedResultsRound == roundNumber) {
                lastFinalizedResultsRound = 0
            }
            lastError?.let { err ->
                mutableState.update { it.copy(errorCode = resolveErrorCode(err)) }
            }
        }
    }

    private fun finishEarlyAsHost() {
        val current = state.value
        val room = current.room ?: return
        if (!current.isHost) return
        screenModelScope.launch {
            finalizePartyResultsUseCase(room.roomCode).onFailure { err ->
                mutableState.update { it.copy(errorCode = resolveErrorCode(err)) }
            }
        }
    }

    private fun returnToLobby() {
        val current = state.value
        val room = current.room ?: return
        if (!current.isHost) return
        screenModelScope.launch {
            returnPartyToLobbyUseCase(room.roomCode).onFailure { err ->
                mutableState.update { it.copy(errorCode = resolveErrorCode(err)) }
            }
        }
    }

    private fun pickRandomTieWinner() {
        val topTied = state.value.evaluation.topTiedItems
        if (topTied.isEmpty()) return
        val currentHighlight = state.value.highlightedTieWinnerKey
        val pool = if (topTied.size > 1 && currentHighlight != null) {
            topTied.filter { it.item.mediaKey != currentHighlight }
        } else {
            topTied
        }
        val chosen = pool[Random.nextInt(pool.size)]
        mutableState.update {
            it.copy(
                highlightedTieWinnerKey = chosen.item.mediaKey,
                tiePickScrollNonce = it.tiePickScrollNonce + 1
            )
        }
    }

    private fun addToPlanToWatch(item: PartyDeckItem) {
        val current = state.value
        val itemKey = item.mediaKey
        if (itemKey in current.addedToPlanKeys || itemKey in current.addingToPlanKeys) return

        mutableState.update { it.copy(addingToPlanKeys = it.addingToPlanKeys + itemKey) }
        screenModelScope.launch {
            addMediaToListUseCase(item.toMediaPreview(), LibraryListType.PLAN_TO_WATCH)
                .onSuccess {
                    mutableState.update {
                        it.copy(
                            addingToPlanKeys = it.addingToPlanKeys - itemKey,
                            addedToPlanKeys = it.addedToPlanKeys + itemKey
                        )
                    }
                }
                .onFailure {
                    mutableState.update {
                        it.copy(addingToPlanKeys = it.addingToPlanKeys - itemKey)
                    }
                }
        }
    }

    fun leaveActiveRoom(resetToEntry: Boolean) {
        val codeToLeave = activeRoomCode ?: state.value.room?.roomCode
        hasExplicitlyLeftRoom = true
        roomObserveJob?.cancel()
        prefsSyncJob?.cancel()
        voteSyncJob?.cancel()
        startDeckJob?.cancel()
        activeRoomCode = null

        if (!codeToLeave.isNullOrBlank()) {
            screenModelScope.launch {
                leavePartyRoomUseCase(codeToLeave)
            }
        }

        if (resetToEntry) {
            mutableState.update {
                it.copy(
                    stage = PartyStage.ENTRY,
                    room = null,
                    participants = emptyList(),
                    isStartingRound = false,
                    isInviteSheetOpen = false,
                    isGenrePickerOpen = false,
                    isLeaveConfirmVisible = false,
                    errorCode = null,
                    roomClosedNotice = false
                )
            }
        }
    }

    private fun resolveErrorCode(err: Throwable): PartyErrorCode {
        return when (err) {
            is PartyDomainException -> err.errorCode
            else -> {
                val msg = err.message?.lowercase().orEmpty()
                if (msg.contains("network") || msg.contains("timeout") || msg.contains("offline")) {
                    PartyErrorCode.NETWORK_ERROR
                } else {
                    PartyErrorCode.UNKNOWN
                }
            }
        }
    }

    override fun onDispose() {
        val codeToLeave = activeRoomCode ?: state.value.room?.roomCode
        roomObserveJob?.cancel()
        prefsSyncJob?.cancel()
        voteSyncJob?.cancel()
        startDeckJob?.cancel()
        activeRoomCode = null
        if (!hasExplicitlyLeftRoom && !codeToLeave.isNullOrBlank()) {
            hasExplicitlyLeftRoom = true
            // PartyRepositoryImpl runs cleanup on its own application-scoped coroutine
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main).launch {
                leavePartyRoomUseCase(codeToLeave)
            }
        }
        super.onDispose()
    }
}
