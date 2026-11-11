package dev.sander212.omnimedia.features.friends.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.gitlive.firebase.firestore.DocumentSnapshot
import dev.gitlive.firebase.firestore.firestore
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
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
    val targetMediaTitle: String? = null,
    val targetMediaPosterUrl: String? = null,
    val targetMediaRating: String? = null,
    val sharedProfileUserId: String? = null,
    val sharedProfileUsername: String? = null,
    val sharedProfileAvatarUrl: String? = null,
    val reviewSnippet: String? = null,
    val status: String = "PENDING",
    val isRead: Boolean = false,
    val createdAt: Long = 0L
)

class FriendsRepositoryImpl : FriendsRepository {
    private val firestore = Firebase.firestore
    private val auth = Firebase.auth

    override fun observeFriends(userId: String?): Flow<List<FriendUser>> {
        val targetUid = userId?.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid ?: return flowOf(emptyList())

        return firestore.collection("users")
            .document(targetUid)
            .collection("friends")
            .snapshots()
            .map { snapshot ->
                val list = mutableListOf<FriendUser>()
                for (doc in snapshot.documents) {
                    val parsed = parseFriendDoc(doc)
                    val friendUid = parsed.uid.ifBlank { doc.id }
                    if (friendUid.isBlank()) continue

                    val enriched = buildFriendUser(
                        uid = friendUid,
                        fallbackUsername = parsed.username,
                        fallbackAvatar = parsed.avatarUrl,
                        relationshipStatus = FriendshipStatus.FRIEND
                    )
                    if (enriched != null) {
                        list.add(enriched)
                    }
                }
                list.toList()
            }
            .catch { emit(emptyList<FriendUser>()) }
    }

    override suspend fun getUserFriends(userId: String): Result<List<FriendUser>> {
        return try {
            val targetUid = userId.takeIf { it.isNotBlank() } ?: auth.currentUser?.uid ?: return Result.success(emptyList())
            val snap = firestore.collection("users")
                .document(targetUid)
                .collection("friends")
                .get()

            val list = mutableListOf<FriendUser>()
            for (doc in snap.documents) {
                val parsed = parseFriendDoc(doc)
                val friendUid = parsed.uid.ifBlank { doc.id }
                if (friendUid.isBlank()) continue

                val enriched = buildFriendUser(
                    uid = friendUid,
                    fallbackUsername = parsed.username,
                    fallbackAvatar = parsed.avatarUrl,
                    relationshipStatus = FriendshipStatus.FRIEND
                )
                if (enriched != null) {
                    list.add(enriched)
                }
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

            val isFriend = runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("friends")
                    .document(targetUserId)
                    .get()
                    .exists
            }.getOrDefault(false)

            if (isFriend) {
                return Result.success(FriendshipStatus.FRIEND to null)
            }

            val incomingNotifId = runCatching {
                val notifSnap = firestore.collection("users")
                    .document(currentUid)
                    .collection("notifications")
                    .get()
                var matchedId: String? = null
                for (doc in notifSnap.documents) {
                    val dto = parseNotificationDoc(doc) ?: continue
                    if (dto.type == "FRIEND_REQUEST" && dto.status == "PENDING" && dto.senderId == targetUserId) {
                        matchedId = dto.id.ifBlank { doc.id }
                        break
                    }
                }
                matchedId
            }.getOrNull()

            if (!incomingNotifId.isNullOrBlank()) {
                return Result.success(FriendshipStatus.REQUEST_RECEIVED to incomingNotifId)
            }

            val isRequestSent = runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("sent_requests")
                    .document(targetUserId)
                    .get()
                    .exists
            }.getOrDefault(false)

            if (isRequestSent) {
                return Result.success(FriendshipStatus.REQUEST_SENT to null)
            }

            Result.success(FriendshipStatus.NONE to null)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun searchUsers(query: String): Result<List<FriendUser>> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(emptyList())
            val cleanQuery = query.trim().removePrefix("@").trim()
            if (cleanQuery.isBlank()) return Result.success(emptyList())

            val friendIds = runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("friends")
                    .get()
                    .documents
                    .map { it.id }
                    .toSet()
            }.getOrDefault(emptySet())

            val sentRequestIds = runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("sent_requests")
                    .get()
                    .documents
                    .map { it.id }
                    .toSet()
            }.getOrDefault(emptySet())

            val incomingRequestBySender = mutableMapOf<String, String>()
            runCatching {
                val notifSnap = firestore.collection("users")
                    .document(currentUid)
                    .collection("notifications")
                    .get()
                for (doc in notifSnap.documents) {
                    val dto = parseNotificationDoc(doc) ?: continue
                    if (dto.type == "FRIEND_REQUEST" && dto.status == "PENDING" && dto.senderId.isNotBlank()) {
                        incomingRequestBySender[dto.senderId] = dto.id.ifBlank { doc.id }
                    }
                }
            }

            val usersSnap = firestore.collection("users").get()
            val matchedUsers = mutableListOf<FriendUser>()

            for (doc in usersSnap.documents) {
                val uid = doc.id
                if (uid == currentUid) continue

                val username = runCatching { doc.get<String>("username") }.getOrNull()?.trim() ?: ""
                if (username.isBlank()) continue

                if (username.contains(cleanQuery, ignoreCase = true)) {
                    val avatarUrl = runCatching { doc.get<String>("avatarUrl") }.getOrNull()?.takeIf { it.isNotBlank() }
                        ?: "https://ui-avatars.com/api/?name=$username&background=5A75B3&color=fff&size=256"

                    val status = when {
                        uid in friendIds -> FriendshipStatus.FRIEND
                        uid in incomingRequestBySender -> FriendshipStatus.REQUEST_RECEIVED
                        uid in sentRequestIds -> FriendshipStatus.REQUEST_SENT
                        else -> FriendshipStatus.NONE
                    }

                    val (moviesCount, seriesCount, animeCount) = fetchWatchedCounts(uid)

                    matchedUsers.add(
                        FriendUser(
                            uid = uid,
                            username = username,
                            avatarUrl = avatarUrl,
                            moviesWatched = moviesCount,
                            seriesWatched = seriesCount,
                            animeWatched = animeCount,
                            relationshipStatus = status,
                            incomingNotificationId = incomingRequestBySender[uid]
                        )
                    )
                    if (matchedUsers.size >= 25) break
                }
            }

            Result.success(matchedUsers)
        } catch (e: Exception) {
            Result.failure(e)
        }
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

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun ignoreFriendRequest(notificationId: String, senderUserId: String): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(Unit)
            val resolvedNotifId = notificationId.ifBlank { "friend_req_$senderUserId" }

            runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("notifications")
                    .document(resolvedNotifId)
                    .delete()
            }

            if (senderUserId.isNotBlank()) {
                runCatching {
                    firestore.collection("users")
                        .document(senderUserId)
                        .collection("sent_requests")
                        .document(currentUid)
                        .delete()
                }
            }

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun removeFriend(friendUserId: String): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(Unit)
            if (friendUserId.isBlank()) return Result.success(Unit)

            runCatching {
                firestore.collection("users")
                    .document(currentUid)
                    .collection("friends")
                    .document(friendUserId)
                    .delete()
            }
            runCatching {
                firestore.collection("users")
                    .document(friendUserId)
                    .collection("friends")
                    .document(currentUid)
                    .delete()
            }

            Result.success(Unit)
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

    override fun observeMailNotifications(): Flow<List<MailNotification>> {
        val currentUid = auth.currentUser?.uid ?: return flowOf(emptyList())

        return firestore.collection("users")
            .document(currentUid)
            .collection("notifications")
            .snapshots()
            .map { snapshot ->
                val notifications = mutableListOf<MailNotification>()
                for (doc in snapshot.documents) {
                    val dto = parseNotificationDoc(doc) ?: continue
                    val parsedType = when (dto.type) {
                        "FRIEND_REQUEST" -> MailNotificationType.FRIEND_REQUEST
                        "FRIEND_ACCEPTED" -> MailNotificationType.FRIEND_ACCEPTED
                        "REVIEW_LIKE" -> MailNotificationType.REVIEW_LIKE
                        "MEDIA_RECOMMENDATION" -> MailNotificationType.MEDIA_RECOMMENDATION
                        "PROFILE_SHARE" -> MailNotificationType.PROFILE_SHARE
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
                    val resolvedName = dto.senderUsername.ifBlank { "User" }
                    val resolvedAvatar = dto.senderAvatarUrl.ifBlank {
                        "https://ui-avatars.com/api/?name=$resolvedName&background=5A75B3&color=fff&size=256"
                    }

                    notifications.add(
                        MailNotification(
                            id = dto.id.ifBlank { doc.id },
                            type = parsedType,
                            senderId = dto.senderId,
                            senderUsername = resolvedName,
                            senderAvatarUrl = resolvedAvatar,
                            targetMediaId = dto.targetMediaId,
                            targetMediaType = parsedMediaType,
                            targetMediaTitle = dto.targetMediaTitle,
                            targetMediaPosterUrl = dto.targetMediaPosterUrl,
                            targetMediaRating = dto.targetMediaRating,
                            sharedProfileUserId = dto.sharedProfileUserId,
                            sharedProfileUsername = dto.sharedProfileUsername,
                            sharedProfileAvatarUrl = dto.sharedProfileAvatarUrl,
                            reviewSnippet = dto.reviewSnippet,
                            status = parsedStatus,
                            isRead = dto.isRead,
                            createdAt = dto.createdAt
                        )
                    )
                }
                notifications.sortedByDescending { it.createdAt }
            }
            .catch { emit(emptyList<MailNotification>()) }
    }

    override suspend fun markAllNotificationsRead(): Result<Unit> {
        return try {
            val currentUid = auth.currentUser?.uid ?: return Result.success(Unit)
            val snap = firestore.collection("users")
                .document(currentUid)
                .collection("notifications")
                .get()

            for (doc in snap.documents) {
                val dto = parseNotificationDoc(doc) ?: continue
                if (!dto.isRead) {
                    runCatching {
                        doc.reference.set(dto.copy(isRead = true))
                    }
                }
            }
            Result.success(Unit)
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
        val targetMediaTitle = runCatching { doc.get<String>("targetMediaTitle") }.getOrNull()
        val targetMediaPosterUrl = runCatching { doc.get<String>("targetMediaPosterUrl") }.getOrNull()
        val targetMediaRating = runCatching { doc.get<String>("targetMediaRating") }.getOrNull()
        val sharedProfileUserId = runCatching { doc.get<String>("sharedProfileUserId") }.getOrNull()
        val sharedProfileUsername = runCatching { doc.get<String>("sharedProfileUsername") }.getOrNull()
        val sharedProfileAvatarUrl = runCatching { doc.get<String>("sharedProfileAvatarUrl") }.getOrNull()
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
            targetMediaTitle = targetMediaTitle,
            targetMediaPosterUrl = targetMediaPosterUrl,
            targetMediaRating = targetMediaRating,
            sharedProfileUserId = sharedProfileUserId,
            sharedProfileUsername = sharedProfileUsername,
            sharedProfileAvatarUrl = sharedProfileAvatarUrl,
            reviewSnippet = reviewSnippet,
            status = status,
            isRead = isRead,
            createdAt = createdAt
        )
    }

    private suspend fun buildFriendUser(
        uid: String,
        fallbackUsername: String,
        fallbackAvatar: String,
        relationshipStatus: FriendshipStatus
    ): FriendUser? {
        val userDoc = runCatching {
            firestore.collection("users").document(uid).get()
        }.getOrNull()

        if (userDoc != null && !userDoc.exists && fallbackUsername.isBlank()) {
            return null
        }

        val dbName = if (userDoc != null && userDoc.exists) {
            runCatching { userDoc.get<String>("username") }.getOrNull()?.takeIf { it.isNotBlank() }
        } else null
        val dbAvatar = if (userDoc != null && userDoc.exists) {
            runCatching { userDoc.get<String>("avatarUrl") }.getOrNull()?.takeIf { it.isNotBlank() }
        } else null

        val resolvedName = dbName ?: fallbackUsername.ifBlank { "User" }
        val resolvedAvatar = dbAvatar
            ?: fallbackAvatar.takeIf { it.isNotBlank() }
            ?: "https://ui-avatars.com/api/?name=$resolvedName&background=5A75B3&color=fff&size=256"

        val (moviesCount, seriesCount, animeCount) = fetchWatchedCounts(uid)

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

    private suspend fun fetchWatchedCounts(uid: String): Triple<Int, Int, Int> {
        return runCatching {
            val snap = firestore.collection("users")
                .document(uid)
                .collection("library")
                .get()

            var movies = 0
            var series = 0
            var anime = 0

            for (doc in snap.documents) {
                val mediaType = runCatching { doc.get<String>("mediaType") }.getOrNull()
                    ?: runCatching { doc.data<LibraryItemDto>().mediaType }.getOrNull()
                    ?: continue
                when (mediaType) {
                    MediaType.MOVIE.name -> movies++
                    MediaType.SERIAL.name -> series++
                    MediaType.ANIME.name -> anime++
                }
            }
            Triple(movies, series, anime)
        }.getOrDefault(Triple(0, 0, 0))
    }

    private suspend fun getBasicUserInfo(
        uid: String,
        fallbackName: String?,
        fallbackAvatar: String?
    ): Pair<String, String> {
        var name = fallbackName?.takeIf { it.isNotBlank() } ?: "User"
        var avatar = fallbackAvatar?.takeIf { it.isNotBlank() } ?: ""

        runCatching {
            val doc = firestore.collection("users").document(uid).get()
            if (doc.exists) {
                val dbName = runCatching { doc.get<String>("username") }.getOrNull()
                val dbAvatar = runCatching { doc.get<String>("avatarUrl") }.getOrNull()
                if (!dbName.isNullOrBlank()) name = dbName
                if (!dbAvatar.isNullOrBlank()) avatar = dbAvatar
            }
        }

        if (avatar.isBlank()) {
            avatar = "https://ui-avatars.com/api/?name=$name&background=5A75B3&color=fff&size=256"
        }
        return name to avatar
    }
}
