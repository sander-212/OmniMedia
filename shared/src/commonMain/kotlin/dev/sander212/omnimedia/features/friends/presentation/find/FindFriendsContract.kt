package dev.sander212.omnimedia.features.friends.presentation.find

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.friends.domain.model.FriendUser

@Immutable
data class FindFriendsState(
    val isLoading: Boolean = true,
    val isSearching: Boolean = false,
    val searchQuery: String = "",
    val friends: List<FriendUser> = emptyList(),
    val searchResults: List<FriendUser> = emptyList(),
    val viewingUserId: String? = null,
    val viewingUsername: String = "",
    val friendToRemove: FriendUser? = null
)

sealed interface FindFriendsEvent {
    data class OnInit(val viewingUserId: String? = null, val viewingUsername: String = "") : FindFriendsEvent
    data class OnSearchQueryChanged(val query: String) : FindFriendsEvent
    data class OnSendFriendRequest(val targetUser: FriendUser) : FindFriendsEvent
    data class OnAcceptFriendRequest(val targetUser: FriendUser) : FindFriendsEvent
    data class OnRequestRemoveFriend(val friendUser: FriendUser) : FindFriendsEvent
    data object OnConfirmRemoveFriend : FindFriendsEvent
    data object OnDismissRemoveFriendDialog : FindFriendsEvent
}
