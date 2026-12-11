package dev.sander212.omnimedia.features.friends.presentation.find

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.friends.domain.model.FriendUser
import dev.sander212.omnimedia.features.friends.domain.model.FriendshipStatus
import dev.sander212.omnimedia.features.friends.domain.usecase.AcceptFriendRequestUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveFriendsUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.RemoveFriendUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SearchUsersUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.SendFriendRequestUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class FindFriendsScreenModel(
    private val observeFriendsUseCase: ObserveFriendsUseCase,
    private val searchUsersUseCase: SearchUsersUseCase,
    private val sendFriendRequestUseCase: SendFriendRequestUseCase,
    private val acceptFriendRequestUseCase: AcceptFriendRequestUseCase,
    private val removeFriendUseCase: RemoveFriendUseCase
) : StateScreenModel<FindFriendsState>(FindFriendsState()) {

    private var friendsJob: Job? = null
    private var searchJob: Job? = null

    fun onEvent(event: FindFriendsEvent) {
        when (event) {
            is FindFriendsEvent.OnInit -> {
                mutableState.update {
                    it.copy(
                        viewingUserId = event.viewingUserId,
                        viewingUsername = event.viewingUsername
                    )
                }
                startObservingFriends(event.viewingUserId)
            }
            is FindFriendsEvent.OnSearchQueryChanged -> {
                val newQuery = event.query
                mutableState.update { it.copy(searchQuery = newQuery) }
                triggerSearch(newQuery)
            }
            is FindFriendsEvent.OnSendFriendRequest -> {
                handleSendRequest(event.targetUser)
            }
            is FindFriendsEvent.OnAcceptFriendRequest -> {
                handleAcceptRequest(event.targetUser)
            }
            is FindFriendsEvent.OnRequestRemoveFriend -> {
                mutableState.update { it.copy(friendToRemove = event.friendUser) }
            }
            is FindFriendsEvent.OnDismissRemoveFriendDialog -> {
                mutableState.update { it.copy(friendToRemove = null) }
            }
            is FindFriendsEvent.OnConfirmRemoveFriend -> {
                val target = state.value.friendToRemove ?: return
                mutableState.update { it.copy(friendToRemove = null) }
                handleRemoveFriend(target)
            }
        }
    }

    private fun startObservingFriends(userId: String?) {
        friendsJob?.cancel()
        friendsJob = screenModelScope.launch {
            observeFriendsUseCase(userId).collectLatest { friendsList ->
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        friends = friendsList
                    )
                }
            }
        }
    }

    private fun triggerSearch(query: String) {
        searchJob?.cancel()
        val clean = query.trim().removePrefix("@").trim()
        if (clean.isBlank()) {
            mutableState.update {
                it.copy(
                    isSearching = false,
                    searchResults = emptyList()
                )
            }
            return
        }

        searchJob = screenModelScope.launch {
            mutableState.update { it.copy(isSearching = true) }
            delay(250)
            searchUsersUseCase(clean).onSuccess { found ->
                mutableState.update {
                    it.copy(
                        isSearching = false,
                        searchResults = found
                    )
                }
            }.onFailure {
                mutableState.update { it.copy(isSearching = false) }
            }
        }
    }

    private fun handleSendRequest(targetUser: FriendUser) {
        val previousStatus = targetUser.relationshipStatus
        mutableState.update { state ->
            state.copy(
                searchResults = state.searchResults.map { user ->
                    if (user.uid == targetUser.uid) {
                        user.copy(relationshipStatus = FriendshipStatus.REQUEST_SENT)
                    } else user
                }
            )
        }
        screenModelScope.launch {
            sendFriendRequestUseCase(targetUser.uid).onFailure {
                mutableState.update { state ->
                    state.copy(
                        searchResults = state.searchResults.map { user ->
                            if (user.uid == targetUser.uid) {
                                user.copy(relationshipStatus = previousStatus)
                            } else user
                        }
                    )
                }
            }
        }
    }

    private fun handleAcceptRequest(targetUser: FriendUser) {
        val previousStatus = targetUser.relationshipStatus
        val notifId = targetUser.incomingNotificationId ?: "friend_req_${targetUser.uid}"
        mutableState.update { state ->
            state.copy(
                searchResults = state.searchResults.map { user ->
                    if (user.uid == targetUser.uid) {
                        user.copy(relationshipStatus = FriendshipStatus.FRIEND)
                    } else user
                }
            )
        }
        screenModelScope.launch {
            acceptFriendRequestUseCase(notifId, targetUser.uid).onFailure {
                mutableState.update { state ->
                    state.copy(
                        searchResults = state.searchResults.map { user ->
                            if (user.uid == targetUser.uid) {
                                user.copy(relationshipStatus = previousStatus)
                            } else user
                        }
                    )
                }
            }
        }
    }

    private fun handleRemoveFriend(friendUser: FriendUser) {
        val previousFriends = state.value.friends
        val previousStatus = friendUser.relationshipStatus
        mutableState.update { state ->
            state.copy(
                friends = state.friends.filterNot { it.uid == friendUser.uid },
                searchResults = state.searchResults.map { user ->
                    if (user.uid == friendUser.uid) {
                        user.copy(relationshipStatus = FriendshipStatus.NONE)
                    } else user
                }
            )
        }
        screenModelScope.launch {
            removeFriendUseCase(friendUser.uid).onFailure {
                mutableState.update { state ->
                    state.copy(
                        friends = previousFriends,
                        searchResults = state.searchResults.map { user ->
                            if (user.uid == friendUser.uid) {
                                user.copy(relationshipStatus = previousStatus)
                            } else user
                        }
                    )
                }
            }
        }
    }
}
