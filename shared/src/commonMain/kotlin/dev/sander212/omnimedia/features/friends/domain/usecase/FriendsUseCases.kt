package dev.sander212.omnimedia.features.friends.domain.usecase

import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.friends.domain.model.MailNotification
import dev.sander212.omnimedia.features.friends.domain.repository.FriendsRepository
import kotlinx.coroutines.flow.Flow

class ObserveFriendsUseCase(private val repository: FriendsRepository) {
    operator fun invoke(userId: String? = null): Flow<List<FriendUser>> {
        return repository.observeFriends(userId)
    }
}

class GetUserFriendsUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(userId: String): Result<List<FriendUser>> {
        return repository.getUserFriends(userId)
    }
}

class GetFriendshipStatusUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(targetUserId: String): Result<Pair<FriendshipStatus, String?>> {
        return repository.getFriendshipStatus(targetUserId)
    }
}

class SearchUsersUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(query: String): Result<List<FriendUser>> {
        return repository.searchUsers(query)
    }
}

class SendFriendRequestUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(targetUserId: String): Result<Unit> {
        return repository.sendFriendRequest(targetUserId)
    }
}

class AcceptFriendRequestUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(notificationId: String, senderUserId: String): Result<Unit> {
        return repository.acceptFriendRequest(notificationId, senderUserId)
    }
}

class IgnoreFriendRequestUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(notificationId: String, senderUserId: String): Result<Unit> {
        return repository.ignoreFriendRequest(notificationId, senderUserId)
    }
}

class RemoveFriendUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(friendUserId: String): Result<Unit> {
        return repository.removeFriend(friendUserId)
    }
}

class ObserveMailNotificationsUseCase(private val repository: FriendsRepository) {
    operator fun invoke(): Flow<List<MailNotification>> {
        return repository.observeMailNotifications()
    }
}

class MarkAllNotificationsReadUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(): Result<Unit> {
        return repository.markAllNotificationsRead()
    }
}

class DeleteMailNotificationUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(notificationId: String): Result<Unit> {
        return repository.deleteNotification(notificationId)
    }
}
