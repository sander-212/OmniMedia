package dev.sander212.omnimedia.features.friends.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.Direction
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.core.utils.AvatarUrlUtils
import dev.sander212.omnimedia.features.friends.domain.model.FriendRequestStatus
import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.friends.domain.model.MailNotification
import dev.sander212.omnimedia.features.friends.domain.model.MailNotificationType
import dev.sander212.omnimedia.features.friends.domain.repository.FriendsRepository
import dev.sander212.omnimedia.features.library.data.repository.LibraryItemDto
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.user.data.repository.UserProfileNotFoundException
import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.time.Clock

@Serializable
data class FriendDocDto(
    val uid: String = "",
    val username: String = "",
    val avatarUrl: String = "",
    val addedAt: Long = 0L
)

@Serializable
data class SentRequestDto(
    val targetUid: String = "",
    val createdAt: Long = 0L
)

@Serializable
data class MailNotificationDto(
    val id: String = "",
    val type: String = "FRIEND_REQUEST",
    val senderId: String = "",
    val senderUsername: String = "",
    val senderAvatarUrl: String = "",
    val targetMediaId: Int? = null,
    val targetMediaType: String? = null,
    val targetMediaIsMovie: Boolean? = null,
    val targetMediaTitle: String? = null,
    val targetMediaPosterUrl: String? = null,
    val targetMediaRating: String? = null,
    val sharedProfileUserId: String? = null,
    val sharedProfileUsername: String? = null,
    val sharedProfileAvatarUrl: String? = null,
    val partyRoomCode: String? = null,
    val partyMediaTypeIndex: Int? = null,
    val partyGenreIds: List<Int> = emptyList(),
    val reviewSnippet: String? = null,
    val status: String = "PENDING",
    val isRead: Boolean = false,
    val createdAt: Long = 0L
)

private sealed interface FriendProfileEmission {
    data object Loading : FriendProfileEmission
    data object Missing : FriendProfileEmission
    data class Loaded(val profile: UserProfile) : FriendProfileEmission
}

private data class CachedWatchedCounts(
    val counts: Triple<Int, Int, Int>,
    val cachedAtMs: Long
)

private data class CachedRelationSets(
    val friendIds: Set<String>,
    val sentRequestIds: Set<String>,
    val cachedAtMs: Long
)

private data class CachedSearchDirectoryEntry(
    val uid: String,
    val username: String,
    val avatarUrl: String?,
    val moviesCount: Int?,
    val seriesCount: Int?,
    val animeCount: Int?
)

class FriendsRepositoryImpl(
    private val userRepository: UserRepository
) : FriendsRepository {
    private val firestore = Firebase.firestore
    private val auth = Firebase.auth
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _sharedFriendsFlows = MutableStateFlow<Map<String, Flow<List<FriendUser>>>>(emptyMap())
    private val _sharedMailFlows = MutableStateFlow<Map<String, Flow<List<MailNotification>>>>(emptyMap())
    private val _activeMailCache = MutableStateFlow<Map<String, List<MailNotification>>>(emptyMap())

    private val _watchedCountsCache = MutableStateFlow<Map<String, CachedWatchedCounts>>(emptyMap())
    private val _relationSetsCache = MutableStateFlow<Map<String, CachedRelationSets>>(emptyMap())
    private val _fallbackUserDirectory = MutableStateFlow<Pair<Long, List<CachedSearchDirectoryEntry>>?>(null)

    companion object {
        private const val COUNTS_TTL_MS = 60_000L
        private const val RELATIONS_TTL_MS = 30_000L
        private const val DIRECTORY_TTL_MS = 300_000L
        private const val SEARCH_LIMIT = 25
        private const val FALLBACK_DIRECTORY_LIMIT = 100
        private const val MAX_LIVE_FRIEND_PROFILES = 30
        private const val MAIL_NOTIFICATIONS_LIMIT = 50
        private const val MAX_LISTENER_RETRIES = 5L
    }

    override fun clearLocalCache() {
        _sharedFriendsFlows.value = emptyMap()
        _sharedMailFlows.value = emptyMap()
        _activeMailCache.value = emptyMap()
        _watchedCountsCache.value = emptyMap()
        _relationSetsCache.value = emptyMap()
        _fallbackUserDirectory.value = null
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun observeFriends(userId: String?): Flow<List<FriendUser>> {
        val targetUid = userId?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid ?: return flowOf(emptyList())

        _sharedFriendsFlows.value[targetUid]?.let { return it }
        val created = firestore.collection("users")
            .document(targetUid)
            .collection("friends")
            .snapshots()
            .flatMapLatest { snapshot ->
                    val friendDocs = snapshot.documents.mapNotNull { doc ->
                        val parsed = parseFriendDoc(doc)
                        val friendUid = parsed.uid.ifBlank { doc.id }
                        if (friendUid.isBlank()) null else parsed.copy(uid = friendUid)
                    }
                    if (friendDocs.isEmpty()) {
                        flowOf(emptyList())
                    } else {
                        val liveDocs = friendDocs.take(MAX_LIVE_FRIEND_PROFILES)
                        val overflowDocs = friendDocs.drop(MAX_LIVE_FRIEND_PROFILES)

                        val liveProfileFlows = liveDocs.map { doc ->
                            val cached = userRepository.getCachedUserProfile(doc.uid)
                            userRepository.observeUserProfile(doc.uid)
                                .map<UserProfile?, FriendProfileEmission> { profile ->
                                    if (profile != null) {
                                        FriendProfileEmission.Loaded(profile)
                                    } else {
                                        FriendProfileEmission.Missing
                                    }
                                }
                                .onStart {
                                    emit(
                                        if (cached != null) {
                                            FriendProfileEmission.Loaded(cached)
                                        } else {
                                            FriendProfileEmission.Loading
                                        }
                                    )
                                }
                                .map { emission -> doc to emission }
                        }

                        combine(liveProfileFlows) { livePairs ->
                            coroutineScope {
                                val liveBuilt = livePairs.map { (doc, emission) ->
                                    async {
                                        buildFriendUserFromEmission(
                                            uid = doc.uid,
                                            emission = emission,
                                            fallbackUsername = doc.username,
                                            fallbackAvatar = doc.avatarUrl,
                                            relationshipStatus = FriendshipStatus.FRIEND
                                        )
                                    }
                                }
                                val overflowBuilt = overflowDocs.map { doc ->
                                    async {
                                        buildFriendUser(
                                            uid = doc.uid,
                                            fallbackUsername = doc.username,
                                            fallbackAvatar = doc.avatarUrl,
                                            relationshipStatus = FriendshipStatus.FRIEND
                                        )
                                    }
                                }
                                (liveBuilt + overflowBuilt).awaitAll().filterNotNull()
                            }
                        }
                    }
                }
                .retryWhen { cause, attempt ->
                    if (cause is CancellationException || attempt >= MAX_LISTENER_RETRIES) {
                        false
                    } else {
                        delay(1_000L * (1L shl attempt.toInt().coerceAtMost(4)))
                        true
                    }
                }
                .catch { emit(emptyList<FriendUser>()) }
                .shareIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(
                        stopTimeoutMillis = 5_000L,
                        replayExpirationMillis = 0L
                    ),
                    replay = 1
                )
        _sharedFriendsFlows.update { current ->
            if (targetUid in current) current else current + (targetUid to created)
        }
        return _sharedFriendsFlows.value[targetUid] ?: created
    }

    override suspend fun getUserFriends(userId: String): Result<List<FriendUser>> {
        return try {
            val targetUid = userId.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid ?: return Result.success(emptyList())
            val snap = firestore.collection("users")
                .document(targetUid)
                .collection("friends")
                .get()

            val list = coroutineScope {
                snap.documents.map { doc ->
                    async {
                        val parsed = parseFriendDoc(doc)
                        val friendUid = parsed.uid.ifBlank { doc.id }
                        if (friendUid.isBlank()) {
                            null
                        } else {
                            buildFriendUser(
                                uid = friendUid,
                                fallbackUsername = parsed.username,
                                fallbackAvatar = parsed.avatarUrl,
                                relationshipStatus = FriendshipStatus.FRIEND
                            )
                        }
                    }
                }.awaitAll().filterNotNull()
            }
            Result.success(list)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getFriendshipStatus(targetUserId: String): Result<Pair<FriendshipStatus, String?>> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(FriendshipStatus.NONE to null)
            if (targetUserId.isBlank() || currentUid == targetUserId) {
                return Result.success(FriendshipStatus.NONE to null)
            }

            val (isFriend, incomingNotifId, isRequestSent) = coroutineScope {
                val friendDeferred = async {
                    runCatching {
                        firestore.collection("users")
                            .document(currentUid)
                            .collection("friends")
                            .document(targetUserId)
                            .get()
                            .exists
                    }.getOrDefault(false)
                }

                val incomingDeferred = async {
                    val cachedMail = _activeMailCache.value[currentUid]
                    if (cachedMail != null) {
                        cachedMail.firstOrNull {
                            it.type == MailNotificationType.FRIEND_REQUEST &&
                                it.status == FriendRequestStatus.PENDING &&
                                it.senderId == targetUserId
                        }?.id
                    } else {
                        runCatching {
                            val expectedId = "friend_req_$targetUserId"
                            val doc = firestore.collection("users")
                                .document(currentUid)
                                .collection("notifications")
                                .document(expectedId)
                                .get()
                            if (doc.exists) {
                                val dto = parseNotificationDoc(doc)
                                if (dto != null && dto.type == "FRIEND_REQUEST" && dto.status == "PENDING") {
                                    dto.id.ifBlank { doc.id }
                                } else null
                            } else null
                        }.getOrNull()
                    }
                }

                val sentDeferred = async {
                    runCatching {
                        firestore.collection("users")
                            .document(currentUid)
                            .collection("sent_requests")
                            .document(targetUserId)
                            .get()
                            .exists
                    }.getOrDefault(false)
                }

                Triple(friendDeferred.await(), incomingDeferred.await(), sentDeferred.await())
            }

            when {
                isFriend -> Result.success(FriendshipStatus.FRIEND to null)
                !incomingNotifId.isNullOrBlank() -> Result.success(FriendshipStatus.REQUEST_RECEIVED to incomingNotifId)
                isRequestSent -> Result.success(FriendshipStatus.REQUEST_SENT to null)
                else -> Result.success(FriendshipStatus.NONE to null)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun searchUsers(query: String): Result<List<FriendUser>> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(emptyList())
            val cleanQuery = query.trim().removePrefix("@").trim()
            if (cleanQuery.isBlank()) return Result.success(emptyList())

            val lowerQuery = cleanQuery.lowercase()

            val (relations, incomingRequestBySender, prefixCandidates) = coroutineScope {
                val relDeferred = async { getRelationSetsCached(currentUid) }
                val incomingDeferred = async { getPendingIncomingRequestsMap(currentUid) }
                val prefixDeferred = async {
                    runCatching {
                        firestore.collection("users")
                            .where {
                                ("usernameLowercase" greaterThanOrEqualTo lowerQuery) and
                                    ("usernameLowercase" lessThanOrEqualTo "$lowerQuery\uf8ff")
                            }
                            .limit(SEARCH_LIMIT)
                            .get()
                            .documents
                            .mapNotNull { doc -> parseDirectoryEntry(doc) }
                    }.getOrDefault(emptyList())
                }
                Triple(relDeferred.await(), incomingDeferred.await(), prefixDeferred.await())
            }

            val candidatesByUid = linkedMapOf<String, CachedSearchDirectoryEntry>()
            for (entry in prefixCandidates) {
                if (entry.uid != currentUid) {
                    candidatesByUid[entry.uid] = entry
                }
            }

            // Fallback to bounded cached directory for substring matches or legacy accounts without usernameLowercase
            if (candidatesByUid.size < 5) {
                val directory = getFallbackDirectoryCached()
                for (entry in directory) {
                    if (entry.uid == currentUid || entry.uid in candidatesByUid) continue
                    if (entry.username.contains(cleanQuery, ignoreCase = true)) {
                        candidatesByUid[entry.uid] = entry
                        if (candidatesByUid.size >= SEARCH_LIMIT) break
                    }
                }
            }

            val matchedUsers = coroutineScope {
                candidatesByUid.values.take(SEARCH_LIMIT).map { entry ->
                    async {
                        val avatarUrl = entry.avatarUrl?.takeIf { it.isNotBlank() }
                            ?: AvatarUrlUtils.buildFallbackAvatarUrl(entry.username)

                        val status = when {
                            entry.uid in relations.friendIds -> FriendshipStatus.FRIEND
                            entry.uid in incomingRequestBySender -> FriendshipStatus.REQUEST_RECEIVED
                            entry.uid in relations.sentRequestIds -> FriendshipStatus.REQUEST_SENT
                            else -> FriendshipStatus.NONE
                        }

                        val (moviesCount, seriesCount, animeCount) = if (entry.moviesCount != null) {
                            Triple(entry.moviesCount, entry.seriesCount ?: 0, entry.animeCount ?: 0)
                        } else {
                            fetchWatchedCountsCached(entry.uid)
                        }

                        FriendUser(
                            uid = entry.uid,
                            username = entry.username,
                            avatarUrl = avatarUrl,
                            moviesWatched = moviesCount,
                            seriesWatched = seriesCount,
                            animeWatched = animeCount,
                            relationshipStatus = status,
                            incomingNotificationId = incomingRequestBySender[entry.uid]
                        )
                    }
                }.awaitAll()
            }

            Result.success(matchedUsers)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun getRelationSetsCached(currentUid: String): CachedRelationSets {
        val now = Clock.System.now().toEpochMilliseconds()
        _relationSetsCache.value[currentUid]?.let { cached ->
            if ((now - cached.cachedAtMs) < RELATIONS_TTL_MS) return cached
        }
        val (friendIds, sentRequestIds) = coroutineScope {
            val friendsDef = async {
                runCatching {
                    firestore.collection("users")
                        .document(currentUid)
                        .collection("friends")
                        .get()
                        .documents
                        .map { it.id }
                        .toSet()
                }.getOrDefault(emptySet())
            }
            val sentDef = async {
                runCatching {
                    firestore.collection("users")
                        .document(currentUid)
                        .collection("sent_requests")
                        .get()
                        .documents
                        .map { it.id }
                        .toSet()
                }.getOrDefault(emptySet())
            }
            friendsDef.await() to sentDef.await()
        }
        val fresh = CachedRelationSets(friendIds, sentRequestIds, now)
        _relationSetsCache.update { it + (currentUid to fresh) }
        return fresh
    }

    private suspend fun getPendingIncomingRequestsMap(currentUid: String): Map<String, String> {
        _activeMailCache.value[currentUid]?.let { cachedMail ->
            return cachedMail
                .filter {
                    it.type == MailNotificationType.FRIEND_REQUEST &&
                        it.status == FriendRequestStatus.PENDING &&
                        it.senderId.isNotBlank()
                }
                .associate { it.senderId to it.id }
        }

        val incomingRequestBySender = mutableMapOf<String, String>()
        runCatching {
            val notifSnap = firestore.collection("users")
                .document(currentUid)
                .collection("notifications")
                .where { "type" equalTo "FRIEND_REQUEST" }
                .get()
            for (doc in notifSnap.documents) {
                val dto = parseNotificationDoc(doc) ?: continue
                if (dto.status == "PENDING" && dto.senderId.isNotBlank()) {
                    incomingRequestBySender[dto.senderId] = dto.id.ifBlank { doc.id }
                }
            }
        }
        return incomingRequestBySender
    }

    private suspend fun getFallbackDirectoryCached(): List<CachedSearchDirectoryEntry> {
        val now = Clock.System.now().toEpochMilliseconds()
        _fallbackUserDirectory.value?.let { (cachedAtMs, cachedList) ->
            if ((now - cachedAtMs) < DIRECTORY_TTL_MS) {
                return cachedList
            }
        }
        val fresh = runCatching {
            firestore.collection("users")
                .limit(FALLBACK_DIRECTORY_LIMIT)
                .get()
                .documents
                .mapNotNull { doc -> parseDirectoryEntry(doc) }
        }.getOrDefault(emptyList())
        _fallbackUserDirectory.value = now to fresh
        return fresh
    }

    private fun parseDirectoryEntry(doc: DocumentSnapshot): CachedSearchDirectoryEntry? {
        val username = runCatching { doc.get<String>("username") }.getOrNull()?.trim().orEmpty()
        if (username.isBlank()) return null
        val avatarUrl = runCatching { doc.get<String>("avatarUrl") }.getOrNull()?.takeIf { it.isNotBlank() }
        val moviesCount = readOptionalInt(doc, "moviesCount")
        val seriesCount = readOptionalInt(doc, "seriesCount")
        val animeCount = readOptionalInt(doc, "animeCount")
        val updatedAt = runCatching { doc.get<Long>("updatedAt") }.getOrDefault(0L)

        userRepository.seedCachedProfile(
            UserProfile(
                uid = doc.id,
                username = username,
                email = runCatching { doc.get<String>("email") }.getOrNull().orEmpty(),
                bio = runCatching { doc.get<String>("bio") }.getOrNull()?.takeIf { it.isNotBlank() },
                avatarUrl = avatarUrl,
                moviesCount = moviesCount,
                seriesCount = seriesCount,
                animeCount = animeCount,
                updatedAt = updatedAt
            )
        )

        return CachedSearchDirectoryEntry(
            uid = doc.id,
            username = username,
            avatarUrl = avatarUrl,
            moviesCount = moviesCount,
            seriesCount = seriesCount,
            animeCount = animeCount
        )
    }

    private fun readOptionalInt(doc: DocumentSnapshot, field: String): Int? {
        return runCatching { doc.get<Int>(field) }.getOrNull()
            ?: runCatching { doc.get<Long>(field).toInt() }.getOrNull()
    }

    override suspend fun sendFriendRequest(targetUserId: String): Result<Unit> {
        return try {
            val currentUser = auth.currentUser ?: throw Exception("User is not authenticated")
            val currentUid = currentUser.uid
            if (currentUid == targetUserId || targetUserId.isBlank()) {
                return Result.success(Unit)
            }

            val now = Clock.System.now().toEpochMilliseconds()
            val (senderName, senderAvatar) = getBasicUserInfo(currentUid, currentUser.displayName, currentUser.photoURL)

            val notifId = "friend_req_$currentUid"
            val notifDto = MailNotificationDto(
                id = notifId,
                type = "FRIEND_REQUEST",
                senderId = currentUid,
                senderUsername = senderName,
                senderAvatarUrl = senderAvatar,
                status = "PENDING",
                isRead = false,
                createdAt = now
            )

            firestore.collection("users")
                .document(targetUserId)
                .collection("notifications")
                .document(notifId)
                .set(notifDto)

            firestore.collection("users")
                .document(currentUid)
                .collection("sent_requests")
                .document(targetUserId)
                .set(SentRequestDto(targetUid = targetUserId, createdAt = now))

            _relationSetsCache.update { it - currentUid }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun acceptFriendRequest(notificationId: String, senderUserId: String): Result<Unit> {
        return try {
            val currentUser = auth.currentUser ?: throw Exception("User is not authenticated")
            val currentUid = currentUser.uid
            if (senderUserId.isBlank()) return Result.success(Unit)

            val now = Clock.System.now().toEpochMilliseconds()
            val (myName, myAvatar) = getBasicUserInfo(currentUid, currentUser.displayName, currentUser.photoURL)
            val (senderName, senderAvatar) = getBasicUserInfo(senderUserId, "User", null)

            val myFriendDoc = FriendDocDto(
                uid = senderUserId,
                username = senderName,
                avatarUrl = senderAvatar,
                addedAt = now
            )
            val senderFriendDoc = FriendDocDto(
                uid = currentUid,
                username = myName,
                avatarUrl = myAvatar,
                addedAt = now
            )

            firestore.collection("users")
                .document(currentUid)
                .collection("friends")
                .document(senderUserId)
                .set(myFriendDoc)

            firestore.collection("users")
                .document(senderUserId)
                .collection("friends")
                .document(currentUid)
                .set(senderFriendDoc)

            runCatching {
                firestore.collection("users")
                    .document(senderUserId)
                    .collection("sent_requests")
                    .document(currentUid)
                    .delete()
            }
            runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("sent_requests")
                    .document(senderUserId)
                    .delete()
            }

            val resolvedNotifId = notificationId.ifBlank { "friend_req_$senderUserId" }
            runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("notifications")
                    .document(resolvedNotifId)
                    .delete()
            }
            if (resolvedNotifId != "friend_req_$senderUserId") {
                runCatching {
                    firestore.collection("users")
                        .document(currentUid)
                        .collection("notifications")
                        .document("friend_req_$senderUserId")
                        .delete()
                }
            }

            runCatching {
                val acceptedNotifId = "friend_acc_$currentUid"
                val acceptedNotif = MailNotificationDto(
                    id = acceptedNotifId,
                    type = "FRIEND_ACCEPTED",
                    senderId = currentUid,
                    senderUsername = myName,
                    senderAvatarUrl = myAvatar,
                    status = "ACCEPTED",
                    isRead = false,
                    createdAt = now
                )
                firestore.collection("users")
                    .document(senderUserId)
                    .collection("notifications")
                    .document(acceptedNotifId)
                    .set(acceptedNotif)
            }

            _relationSetsCache.update { it - currentUid }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun ignoreFriendRequest(notificationId: String, senderUserId: String): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            val resolvedNotifId = notificationId.ifBlank { "friend_req_$senderUserId" }

            firestore.collection("users")
                .document(currentUid)
                .collection("notifications")
                .document(resolvedNotifId)
                .delete()

            if (senderUserId.isNotBlank()) {
                runCatching {
                    firestore.collection("users")
                        .document(senderUserId)
                        .collection("sent_requests")
                        .document(currentUid)
                        .delete()
                }
            }

            _relationSetsCache.update { it - currentUid }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeFriend(friendUserId: String): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid ?: throw Exception("User is not authenticated")
            if (friendUserId.isBlank()) return Result.success(Unit)

            firestore.collection("users")
                .document(currentUid)
                .collection("friends")
                .document(friendUserId)
                .delete()

            runCatching {
                firestore.collection("users")
                    .document(friendUserId)
                    .collection("friends")
                    .document(currentUid)
                    .delete()
            }

            _relationSetsCache.update { it - currentUid }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun shareMediaWithUser(recipientUserId: String, media: MediaPreview): Result<Unit> {
        return try {
            val currentUser = auth.currentUser ?: throw Exception("User is not authenticated")
            val currentUid = currentUser.uid
            if (recipientUserId.isBlank() || recipientUserId == currentUid) {
                return Result.success(Unit)
            }

            val now = Clock.System.now().toEpochMilliseconds()
            val (senderName, senderAvatar) = getBasicUserInfo(currentUid, currentUser.displayName, currentUser.photoURL)
            val notifId = "media_rec_${currentUid}_${media.mediaType.name}_${media.id}"

            val dto = MailNotificationDto(
                id = notifId,
                type = "MEDIA_RECOMMENDATION",
                senderId = currentUid,
                senderUsername = senderName,
                senderAvatarUrl = senderAvatar,
                targetMediaId = media.id,
                targetMediaType = media.mediaType.name,
                targetMediaIsMovie = media.isMovie,
                targetMediaTitle = media.title,
                targetMediaPosterUrl = media.posterUrl,
                targetMediaRating = media.rating,
                status = "NONE",
                isRead = false,
                createdAt = now
            )

            firestore.collection("users")
                .document(recipientUserId)
                .collection("notifications")
                .document(notifId)
                .set(dto)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun shareProfileWithUser(
        recipientUserId: String,
        profileUserId: String,
        profileUsername: String,
        profileAvatarUrl: String
    ): Result<Unit> {
        return try {
            val currentUser = auth.currentUser ?: throw Exception("User is not authenticated")
            val currentUid = currentUser.uid
            if (recipientUserId.isBlank() || profileUserId.isBlank() || recipientUserId == currentUid) {
                return Result.success(Unit)
            }

            val now = Clock.System.now().toEpochMilliseconds()
            val (senderName, senderAvatar) = getBasicUserInfo(currentUid, currentUser.displayName, currentUser.photoURL)
            val notifId = "profile_share_${currentUid}_${profileUserId}"

            val dto = MailNotificationDto(
                id = notifId,
                type = "PROFILE_SHARE",
                senderId = currentUid,
                senderUsername = senderName,
                senderAvatarUrl = senderAvatar,
                sharedProfileUserId = profileUserId,
                sharedProfileUsername = profileUsername,
                sharedProfileAvatarUrl = profileAvatarUrl,
                status = "NONE",
                isRead = false,
                createdAt = now
            )

            firestore.collection("users")
                .document(recipientUserId)
                .collection("notifications")
                .document(notifId)
                .set(dto)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPartyInvite(
        recipientUserId: String,
        roomCode: String,
        mediaTypeIndex: Int,
        genreIds: List<Int>
    ): Result<Unit> {
        return try {
            val currentUser = auth.currentUser ?: throw Exception("User is not authenticated")
            val currentUid = currentUser.uid
            val cleanCode = roomCode.uppercase().filter { it.isLetterOrDigit() }.take(6)
            if (recipientUserId.isBlank() || cleanCode.isBlank() || recipientUserId == currentUid) {
                return Result.success(Unit)
            }

            val now = Clock.System.now().toEpochMilliseconds()
            val (senderName, senderAvatar) = getBasicUserInfo(currentUid, currentUser.displayName, currentUser.photoURL)
            val notifId = "party_inv_${cleanCode}_${currentUid}"

            val dto = MailNotificationDto(
                id = notifId,
                type = "PARTY_INVITE",
                senderId = currentUid,
                senderUsername = senderName,
                senderAvatarUrl = senderAvatar,
                partyRoomCode = cleanCode,
                partyMediaTypeIndex = mediaTypeIndex,
                partyGenreIds = genreIds.distinct().take(5),
                status = "PENDING",
                isRead = false,
                createdAt = now
            )

            firestore.collection("users")
                .document(recipientUserId)
                .collection("notifications")
                .document(notifId)
                .set(dto)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun observeMailNotifications(): Flow<List<MailNotification>> {
        val currentUid = auth.currentUser?.uid ?: return flowOf(emptyList())

        _sharedMailFlows.value[currentUid]?.let { return it }
        val created = firestore.collection("users")
            .document(currentUid)
            .collection("notifications")
            .orderBy("createdAt", Direction.DESCENDING)
            .limit(MAIL_NOTIFICATIONS_LIMIT)
            .snapshots()
            .map { snapshot ->
                    val rawDtos = snapshot.documents.mapNotNull { doc -> parseNotificationDoc(doc) }
                    val userIdsToResolve = buildSet {
                        rawDtos.forEach { dto ->
                            if (dto.senderId.isNotBlank()) add(dto.senderId)
                            dto.sharedProfileUserId?.takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                    val liveProfiles = coroutineScope {
                        userIdsToResolve.map { uid ->
                            async { uid to userRepository.getUserProfile(uid).getOrNull() }
                        }.awaitAll().toMap()
                    }

                    val notifications = mutableListOf<MailNotification>()
                    for (dto in rawDtos) {
                        val parsedType = when (dto.type) {
                            "FRIEND_REQUEST" -> MailNotificationType.FRIEND_REQUEST
                            "FRIEND_ACCEPTED" -> MailNotificationType.FRIEND_ACCEPTED
                            "REVIEW_LIKE" -> MailNotificationType.REVIEW_LIKE
                            "MEDIA_RECOMMENDATION" -> MailNotificationType.MEDIA_RECOMMENDATION
                            "PROFILE_SHARE" -> MailNotificationType.PROFILE_SHARE
                            "PARTY_INVITE" -> MailNotificationType.PARTY_INVITE
                            else -> continue
                        }
                        val parsedStatus = when (dto.status) {
                            "PENDING" -> FriendRequestStatus.PENDING
                            "ACCEPTED" -> FriendRequestStatus.ACCEPTED
                            "IGNORED" -> FriendRequestStatus.IGNORED
                            else -> FriendRequestStatus.NONE
                        }
                        if (parsedStatus == FriendRequestStatus.IGNORED) continue

                        val parsedMediaType = dto.targetMediaType?.let {
                            runCatching { MediaType.valueOf(it) }.getOrNull()
                        }
                        val liveSender = liveProfiles[dto.senderId]
                        val resolvedName = liveSender?.username?.takeIf { it.isNotBlank() }
                            ?: dto.senderUsername.ifBlank { "User" }
                        val resolvedAvatar = liveSender?.avatarUrl?.takeIf { it.isNotBlank() }
                            ?: dto.senderAvatarUrl.takeIf { it.isNotBlank() }
                            ?: AvatarUrlUtils.buildFallbackAvatarUrl(resolvedName)

                        val liveShared = dto.sharedProfileUserId?.let { liveProfiles[it] }
                        val resolvedSharedUsername = liveShared?.username?.takeIf { it.isNotBlank() }
                            ?: dto.sharedProfileUsername
                        val resolvedSharedAvatar = liveShared?.avatarUrl?.takeIf { it.isNotBlank() }
                            ?: dto.sharedProfileAvatarUrl

                        notifications.add(
                            MailNotification(
                                id = dto.id,
                                type = parsedType,
                                senderId = dto.senderId,
                                senderUsername = resolvedName,
                                senderAvatarUrl = resolvedAvatar,
                                targetMediaId = dto.targetMediaId,
                                targetMediaType = parsedMediaType,
                                targetMediaIsMovie = dto.targetMediaIsMovie,
                                targetMediaTitle = dto.targetMediaTitle,
                                targetMediaPosterUrl = dto.targetMediaPosterUrl,
                                targetMediaRating = dto.targetMediaRating,
                                sharedProfileUserId = dto.sharedProfileUserId,
                                sharedProfileUsername = resolvedSharedUsername,
                                sharedProfileAvatarUrl = resolvedSharedAvatar,
                                partyRoomCode = dto.partyRoomCode,
                                partyMediaTypeIndex = dto.partyMediaTypeIndex,
                                partyGenreIds = dto.partyGenreIds,
                                reviewSnippet = dto.reviewSnippet,
                                status = parsedStatus,
                                isRead = dto.isRead,
                                createdAt = dto.createdAt
                            )
                        )
                    }
                    notifications.sortedByDescending { it.createdAt }
                }
                .onEach { list ->
                    _activeMailCache.update { it + (currentUid to list) }
                }
                .retryWhen { cause, attempt ->
                    if (cause is CancellationException || attempt >= MAX_LISTENER_RETRIES) {
                        false
                    } else {
                        delay(1_000L * (1L shl attempt.toInt().coerceAtMost(4)))
                        true
                    }
                }
                .catch { emit(_activeMailCache.value[currentUid] ?: emptyList()) }
                .onCompletion {
                    _activeMailCache.update { it - currentUid }
                }
                .shareIn(
                    scope = scope,
                    started = SharingStarted.WhileSubscribed(
                        stopTimeoutMillis = 5_000L,
                        replayExpirationMillis = 0L
                    ),
                    replay = 1
                )
        _sharedMailFlows.update { current ->
            if (currentUid in current) current else current + (currentUid to created)
        }
        return _sharedMailFlows.value[currentUid] ?: created
    }

    override suspend fun markAllNotificationsRead(): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(Unit)
            val snap = firestore.collection("users")
                .document(currentUid)
                .collection("notifications")
                .where { "isRead" equalTo false }
                .limit(MAIL_NOTIFICATIONS_LIMIT)
                .get()

            if (snap.documents.isNotEmpty()) {
                snap.documents.chunked(400).forEach { chunk ->
                    val batch = firestore.batch()
                    chunk.forEach { doc ->
                        batch.set(doc.reference, mapOf("isRead" to true), merge = true)
                    }
                    batch.commit()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteNotification(notificationId: String): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(Unit)
            if (notificationId.isBlank()) return Result.success(Unit)

            firestore.collection("users")
                .document(currentUid)
                .collection("notifications")
                .document(notificationId)
                .delete()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun parseFriendDoc(doc: DocumentSnapshot): FriendDocDto {
        runCatching {
            val dto = doc.data<FriendDocDto>()
            if (dto.uid.isNotBlank() || dto.username.isNotBlank()) {
                return dto.copy(uid = dto.uid.ifBlank { doc.id })
            }
        }
        val uid = runCatching { doc.get<String>("uid") }.getOrNull()?.takeIf { it.isNotBlank() } ?: doc.id
        val username = runCatching { doc.get<String>("username") }.getOrNull() ?: ""
        val avatarUrl = runCatching { doc.get<String>("avatarUrl") }.getOrNull() ?: ""
        val addedAt = runCatching { doc.get<Long>("addedAt") }.getOrNull() ?: 0L
        return FriendDocDto(
            uid = uid,
            username = username,
            avatarUrl = avatarUrl,
            addedAt = addedAt
        )
    }

    private fun parseNotificationDoc(doc: DocumentSnapshot): MailNotificationDto? {
        runCatching {
            val dto = doc.data<MailNotificationDto>()
            if (dto.senderId.isNotBlank()) {
                return dto.copy(id = dto.id.ifBlank { doc.id })
            }
        }
        val senderId = runCatching { doc.get<String>("senderId") }.getOrNull() ?: return null
        if (senderId.isBlank()) return null

        val id = runCatching { doc.get<String>("id") }.getOrNull()?.takeIf { it.isNotBlank() } ?: doc.id
        val type = runCatching { doc.get<String>("type") }.getOrNull() ?: "FRIEND_REQUEST"
        val senderUsername = runCatching { doc.get<String>("senderUsername") }.getOrNull() ?: "User"
        val senderAvatarUrl = runCatching { doc.get<String>("senderAvatarUrl") }.getOrNull() ?: ""
        val targetMediaId = runCatching { doc.get<Int>("targetMediaId") }.getOrNull()
        val targetMediaType = runCatching { doc.get<String>("targetMediaType") }.getOrNull()
        val targetMediaIsMovie = runCatching { doc.get<Boolean>("targetMediaIsMovie") }.getOrNull()
        val targetMediaTitle = runCatching { doc.get<String>("targetMediaTitle") }.getOrNull()
        val targetMediaPosterUrl = runCatching { doc.get<String>("targetMediaPosterUrl") }.getOrNull()
        val targetMediaRating = runCatching { doc.get<String>("targetMediaRating") }.getOrNull()
        val sharedProfileUserId = runCatching { doc.get<String>("sharedProfileUserId") }.getOrNull()
        val sharedProfileUsername = runCatching { doc.get<String>("sharedProfileUsername") }.getOrNull()
        val sharedProfileAvatarUrl = runCatching { doc.get<String>("sharedProfileAvatarUrl") }.getOrNull()
        val partyRoomCode = runCatching { doc.get<String>("partyRoomCode") }.getOrNull()
        val partyMediaTypeIndex = readOptionalInt(doc, "partyMediaTypeIndex")
        val partyGenreIds = runCatching { doc.get<List<Int>>("partyGenreIds") }.getOrNull()
            ?: runCatching { doc.get<List<Long>>("partyGenreIds").map { it.toInt() } }.getOrNull()
            ?: emptyList()
        val reviewSnippet = runCatching { doc.get<String>("reviewSnippet") }.getOrNull()
        val status = runCatching { doc.get<String>("status") }.getOrNull() ?: "PENDING"
        val isRead = runCatching { doc.get<Boolean>("isRead") }.getOrNull() ?: false
        val createdAt = runCatching { doc.get<Long>("createdAt") }.getOrNull() ?: 0L

        return MailNotificationDto(
            id = id,
            type = type,
            senderId = senderId,
            senderUsername = senderUsername,
            senderAvatarUrl = senderAvatarUrl,
            targetMediaId = targetMediaId,
            targetMediaType = targetMediaType,
            targetMediaIsMovie = targetMediaIsMovie,
            targetMediaTitle = targetMediaTitle,
            targetMediaPosterUrl = targetMediaPosterUrl,
            targetMediaRating = targetMediaRating,
            sharedProfileUserId = sharedProfileUserId,
            sharedProfileUsername = sharedProfileUsername,
            sharedProfileAvatarUrl = sharedProfileAvatarUrl,
            partyRoomCode = partyRoomCode,
            partyMediaTypeIndex = partyMediaTypeIndex,
            partyGenreIds = partyGenreIds,
            reviewSnippet = reviewSnippet,
            status = status,
            isRead = isRead,
            createdAt = createdAt
        )
    }

    private suspend fun buildFriendUserFromEmission(
        uid: String,
        emission: FriendProfileEmission,
        fallbackUsername: String,
        fallbackAvatar: String,
        relationshipStatus: FriendshipStatus
    ): FriendUser? {
        if (emission is FriendProfileEmission.Missing && fallbackUsername.isBlank()) {
            return null
        }

        val profile = (emission as? FriendProfileEmission.Loaded)?.profile
        val resolvedName = profile?.username?.takeIf { it.isNotBlank() }
            ?: fallbackUsername.ifBlank { "User" }
        val resolvedAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: fallbackAvatar.takeIf { it.isNotBlank() }
            ?: AvatarUrlUtils.buildFallbackAvatarUrl(resolvedName)

        val (moviesCount, seriesCount, animeCount) = if (profile?.moviesCount != null) {
            Triple(profile.moviesCount, profile.seriesCount ?: 0, profile.animeCount ?: 0)
        } else if (emission is FriendProfileEmission.Loading) {
            _watchedCountsCache.value[uid]?.counts ?: Triple(0, 0, 0)
        } else {
            fetchWatchedCountsCached(uid)
        }

        return FriendUser(
            uid = uid,
            username = resolvedName,
            avatarUrl = resolvedAvatar,
            moviesWatched = moviesCount,
            seriesWatched = seriesCount,
            animeWatched = animeCount,
            relationshipStatus = relationshipStatus
        )
    }

    private suspend fun buildFriendUser(
        uid: String,
        fallbackUsername: String,
        fallbackAvatar: String,
        relationshipStatus: FriendshipStatus
    ): FriendUser? {
        val profileResult = userRepository.getUserProfile(uid)
        if (profileResult.exceptionOrNull() is UserProfileNotFoundException && fallbackUsername.isBlank()) {
            return null
        }
        val profile = profileResult.getOrNull()

        val resolvedName = profile?.username?.takeIf { it.isNotBlank() }
            ?: fallbackUsername.ifBlank { "User" }
        val resolvedAvatar = profile?.avatarUrl?.takeIf { it.isNotBlank() }
            ?: fallbackAvatar.takeIf { it.isNotBlank() }
            ?: AvatarUrlUtils.buildFallbackAvatarUrl(resolvedName)

        val (moviesCount, seriesCount, animeCount) = if (profile?.moviesCount != null) {
            Triple(profile.moviesCount, profile.seriesCount ?: 0, profile.animeCount ?: 0)
        } else {
            fetchWatchedCountsCached(uid)
        }

        return FriendUser(
            uid = uid,
            username = resolvedName,
            avatarUrl = resolvedAvatar,
            moviesWatched = moviesCount,
            seriesWatched = seriesCount,
            animeWatched = animeCount,
            relationshipStatus = relationshipStatus
        )
    }

    private suspend fun fetchWatchedCountsCached(uid: String): Triple<Int, Int, Int> {
        val now = Clock.System.now().toEpochMilliseconds()
        _watchedCountsCache.value[uid]?.let { cached ->
            if ((now - cached.cachedAtMs) < COUNTS_TTL_MS) return cached.counts
        }

        val counts = runCatching {
            val snap = firestore.collection("users")
                .document(uid)
                .collection("library")
                .get()

            var movies = 0
            var series = 0
            var anime = 0

            for (doc in snap.documents) {
                val dto = runCatching { doc.data<LibraryItemDto>() }.getOrNull()
                val listType = dto?.listType
                    ?: runCatching { doc.get<String>("listType") }.getOrNull()
                    ?: LibraryListType.WATCHED.name
                if (listType != LibraryListType.WATCHED.name && listType != LibraryListType.FAVORITES.name) {
                    continue
                }
                val mediaType = dto?.mediaType
                    ?: runCatching { doc.get<String>("mediaType") }.getOrNull()
                    ?: continue
                when (mediaType) {
                    MediaType.MOVIE.name -> movies++
                    MediaType.SERIAL.name -> series++
                    MediaType.ANIME.name -> anime++
                }
            }
            Triple(movies, series, anime)
        }.getOrDefault(Triple(0, 0, 0))

        _watchedCountsCache.update { it + (uid to CachedWatchedCounts(counts, now)) }
        return counts
    }

    private suspend fun getBasicUserInfo(
        uid: String,
        fallbackName: String?,
        fallbackAvatar: String?
    ): Pair<String, String> {
        var name = fallbackName?.takeIf { it.isNotBlank() } ?: "User"
        var avatar = fallbackAvatar?.takeIf { it.isNotBlank() } ?: ""

        val profile = userRepository.getUserProfile(uid).getOrNull()
        if (profile != null) {
            if (profile.username.isNotBlank()) name = profile.username
            if (!profile.avatarUrl.isNullOrBlank()) avatar = profile.avatarUrl
        }

        if (avatar.isBlank()) {
            avatar = AvatarUrlUtils.buildFallbackAvatarUrl(name)
        }
        return name to avatar
    }
}
