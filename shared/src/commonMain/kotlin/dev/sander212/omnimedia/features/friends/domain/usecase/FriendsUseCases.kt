package dev.sander212.omnimedia.features.friends.domain.usecase

import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.friends.domain.model.MailNotification
import dev.sander212.omnimedia.features.friends.domain.repository.FriendsRepository
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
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

class ShareMediaWithUserUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(recipientUserId: String, media: MediaPreview): Result<Unit> {
        return repository.shareMediaWithUser(recipientUserId, media)
    }
}

class ShareProfileWithUserUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(
        recipientUserId: String,
        profileUserId: String,
        profileUsername: String,
        profileAvatarUrl: String
    ): Result<Unit> {
        return repository.shareProfileWithUser(
            recipientUserId = recipientUserId,
            profileUserId = profileUserId,
            profileUsername = profileUsername,
            profileAvatarUrl = profileAvatarUrl
        )
    }
}

class SendPartyInviteUseCase(private val repository: FriendsRepository) {
    suspend operator fun invoke(
        recipientUserId: String,
        roomCode: String,
        mediaTypeIndex: Int,
        genreIds: List<Int>
    ): Result<Unit> {
        return repository.sendPartyInvite(
            recipientUserId = recipientUserId,
            roomCode = roomCode,
            mediaTypeIndex = mediaTypeIndex,
            genreIds = genreIds
        )
    }
}
