package dev.sander212.omnimedia.features.friends.presentation.mail

import androidx.compose.runtime.Immutable
import dev.sander212.omnimedia.features.friends.domain.model.MailNotification

enum class MailFilterTab {
    ALL,
    ACTIVITY,
    INVITES
}

@Immutable
data class MailState(
    val isLoading: Boolean = true,
    val selectedTab: MailFilterTab = MailFilterTab.ALL,
    val notifications: List<MailNotification> = emptyList()
)

sealed interface MailEvent {
    data class OnTabSelected(val tab: MailFilterTab) : MailEvent
    data class OnAcceptFriendRequest(val notification: MailNotification) : MailEvent
    data class OnIgnoreFriendRequest(val notification: MailNotification) : MailEvent
    data class OnAcceptPartyInvite(val notification: MailNotification) : MailEvent
    data class OnDeclinePartyInvite(val notification: MailNotification) : MailEvent
    data class OnDeleteNotification(val notification: MailNotification) : MailEvent
}
