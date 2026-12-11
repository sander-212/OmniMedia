package dev.sander212.omnimedia.features.friends.presentation.mail

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.friends.domain.usecase.AcceptFriendRequestUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.DeleteMailNotificationUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.IgnoreFriendRequestUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.MarkAllNotificationsReadUseCase
import dev.sander212.omnimedia.features.friends.domain.usecase.ObserveMailNotificationsUseCase
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MailScreenModel(
    private val observeMailNotificationsUseCase: ObserveMailNotificationsUseCase,
    private val acceptFriendRequestUseCase: AcceptFriendRequestUseCase,
    private val ignoreFriendRequestUseCase: IgnoreFriendRequestUseCase,
    private val markAllNotificationsReadUseCase: MarkAllNotificationsReadUseCase,
    private val deleteMailNotificationUseCase: DeleteMailNotificationUseCase
) : StateScreenModel<MailState>(MailState()) {

    init {
        screenModelScope.launch {
            observeMailNotificationsUseCase().collectLatest { list ->
                mutableState.update {
                    it.copy(
                        isLoading = false,
                        notifications = list
                    )
                }
            }
        }
        screenModelScope.launch {
            markAllNotificationsReadUseCase()
        }
    }

    fun onEvent(event: MailEvent) {
        when (event) {
            is MailEvent.OnTabSelected -> {
                mutableState.update { it.copy(selectedTab = event.tab) }
            }
            is MailEvent.OnAcceptFriendRequest -> {
                val target = event.notification
                mutableState.update { state ->
                    state.copy(
                        notifications = state.notifications.filterNot { it.id == target.id }
                    )
                }
                screenModelScope.launch {
                    acceptFriendRequestUseCase(target.id, target.senderId).onFailure {
                        restoreNotification(target)
                    }
                }
            }
            is MailEvent.OnIgnoreFriendRequest -> {
                val target = event.notification
                mutableState.update { state ->
                    state.copy(
                        notifications = state.notifications.filterNot { it.id == target.id }
                    )
                }
                screenModelScope.launch {
                    ignoreFriendRequestUseCase(target.id, target.senderId).onFailure {
                        restoreNotification(target)
                    }
                }
            }
            is MailEvent.OnAcceptPartyInvite -> {
                val target = event.notification
                mutableState.update { state ->
                    state.copy(
                        notifications = state.notifications.filterNot { it.id == target.id }
                    )
                }
                screenModelScope.launch {
                    deleteMailNotificationUseCase(target.id)
                }
            }
            is MailEvent.OnDeclinePartyInvite -> {
                val target = event.notification
                mutableState.update { state ->
                    state.copy(
                        notifications = state.notifications.filterNot { it.id == target.id }
                    )
                }
                screenModelScope.launch {
                    deleteMailNotificationUseCase(target.id).onFailure {
                        restoreNotification(target)
                    }
                }
            }
            is MailEvent.OnDeleteNotification -> {
                val target = event.notification
                mutableState.update { state ->
                    state.copy(
                        notifications = state.notifications.filterNot { it.id == target.id }
                    )
                }
                screenModelScope.launch {
                    deleteMailNotificationUseCase(target.id).onFailure {
                        restoreNotification(target)
                    }
                }
            }
        }
    }

    private fun restoreNotification(notification: dev.sander212.omnimedia.features.friends.domain.model.MailNotification) {
        mutableState.update { state ->
            if (state.notifications.any { it.id == notification.id }) {
                state
            } else {
                state.copy(
                    notifications = (state.notifications + notification).sortedByDescending { it.createdAt }
                )
            }
        }
    }
}
