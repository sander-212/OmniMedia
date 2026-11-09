package dev.sander212.omnimedia.features.friends.domain.repository

import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.friends.domain.model.MailNotification
import kotlinx.coroutines.flow.Flow

interface FriendsRepository {
    fun observeFriends(userId: String? = null): Flow<List<FriendUser>>
    suspend fun getUserFriends(userId: String): Result<List<FriendUser>>
    suspend fun getFriendshipStatus(targetUserId: String): Result<Pair<FriendshipStatus, String?>>
    suspend fun searchUsers(query: String): Result<List<FriendUser>>
    suspend fun sendFriendRequest(targetUserId: String): Result<Unit>
    suspend fun acceptFriendRequest(notificationId: String, senderUserId: String): Result<Unit>
    suspend fun ignoreFriendRequest(notificationId: String, senderUserId: String): Result<Unit>
    suspend fun removeFriend(friendUserId: String): Result<Unit>
    fun observeMailNotifications(): Flow<List<MailNotification>>
    suspend fun markAllNotificationsRead(): Result<Unit>
    suspend fun deleteNotification(notificationId: String): Result<Unit>
}
