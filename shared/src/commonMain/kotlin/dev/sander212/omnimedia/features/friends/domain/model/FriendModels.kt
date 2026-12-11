package dev.sander212.omnimedia.features.friends.domain.model

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.media.domain.model.MediaType

enum class FriendshipStatus {
    NONE,
    FRIEND,
    REQUEST_SENT,
    REQUEST_RECEIVED
}

@Immutable
data class FriendUser(
    val uid: String,
    val username: String,
    val avatarUrl: String,
    val moviesWatched: Int = 0,
    val seriesWatched: Int = 0,
    val animeWatched: Int = 0,
    val relationshipStatus: FriendshipStatus = FriendshipStatus.NONE,
    val incomingNotificationId: String? = null
)

enum class MailNotificationType {
    FRIEND_REQUEST,
    FRIEND_ACCEPTED,
    REVIEW_LIKE,
    MEDIA_RECOMMENDATION,
    PROFILE_SHARE,
    PARTY_INVITE
}

enum class FriendRequestStatus {
    NONE,
    PENDING,
    ACCEPTED,
    IGNORED
}

@Immutable
data class MailNotification(
    val id: String,
    val type: MailNotificationType,
    val senderId: String,
    val senderUsername: String,
    val senderAvatarUrl: String,
    val targetMediaId: Int? = null,
    val targetMediaType: MediaType? = null,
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
    val status: FriendRequestStatus = FriendRequestStatus.NONE,
    val isRead: Boolean = false,
    val createdAt: Long = 0L
)
