package dev.sander212.omnimedia.features.party.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.core.screen.ScreenKey
import cafe.adriel.voyager.core.screen.uniqueScreenKey
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.utils.NavigationBackGuard
import dev.sander212.omnimedia.features.friends.domain.usecase.DeleteMailNotificationUseCase
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.party.presentation.components.PartyAccentDeepBlue
import dev.sander212.omnimedia.features.party.presentation.components.PartyAccentEmerald
import dev.sander212.omnimedia.features.party.presentation.components.PartyAccentIndigo
import dev.sander212.omnimedia.features.party.presentation.components.PartyAccentRose
import dev.sander212.omnimedia.features.party.presentation.components.PartyEntryContent
import dev.sander212.omnimedia.features.party.presentation.components.PartyLobbyContent
import dev.sander212.omnimedia.features.party.presentation.components.PartyMatchCelebrationContent
import dev.sander212.omnimedia.features.party.presentation.components.PartyResultsContent
import dev.sander212.omnimedia.features.party.presentation.components.PartySwipingContent
import dev.sander212.omnimedia.features.party.presentation.components.PartyWaitingOthersContent
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import org.koin.compose.koinInject

data class PartyModeScreen(
    val initialRoomCode: String? = null,
    val inviteNotificationId: String? = null
) : Screen {

    override val key: ScreenKey = uniqueScreenKey

    @OptIn(ExperimentalComposeUiApi::class)
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<PartyScreenModel>()
        val deleteMailNotificationUseCase = koinInject<DeleteMailNotificationUseCase>()
        val state by screenModel.state.collectAsState()
        var inviteCleared by remember(inviteNotificationId) { mutableStateOf(false) }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF0D0E13) else Color(0xFFF5F6FA)
        var swipeDragProgress by remember { mutableStateOf(0f) }

        LaunchedEffect(initialRoomCode) {
            screenModel.onEvent(PartyEvent.OnInit(initialRoomCode))
        }

        LaunchedEffect(state.stage) {
            if (state.stage != PartyStage.SWIPING) {
                swipeDragProgress = 0f
            }
        }

        val isInsideRoom = state.stage != PartyStage.ENTRY && state.room != null
        LaunchedEffect(isInsideRoom, inviteNotificationId) {
            if (isInsideRoom && !inviteCleared && !inviteNotificationId.isNullOrBlank()) {
                inviteCleared = true
                deleteMailNotificationUseCase(inviteNotificationId)
            }
        }
        DisposableEffect(isInsideRoom) {
            NavigationBackGuard.setBlocked("party_room", isInsideRoom)
            onDispose {
                NavigationBackGuard.setBlocked("party_room", false)
            }
        }
        BackHandler(enabled = isInsideRoom) {
            screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(true))
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
        ) {
            PartyAmbientBackdrop(
                stage = state.stage,
                dragProgress = swipeDragProgress,
                isDark = isDark
            )

            AnimatedContent(
                targetState = state.stage,
                transitionSpec = {
                    fadeIn(tween(260)) togetherWith fadeOut(tween(180))
                },
                label = "partyStageTransition"
            ) { stage ->
                when (stage) {
                    PartyStage.ENTRY -> {
                        PartyEntryContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onBackClick = { navigator.pop() }
                        )
                    }

                    PartyStage.LOBBY -> {
                        PartyLobbyContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onBackClick = { screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(true)) }
                        )
                    }

                    PartyStage.SWIPING -> {
                        PartySwipingContent(
                            state = state,
                            dragProgress = swipeDragProgress,
                            onDragProgressChanged = { swipeDragProgress = it },
                            onEvent = screenModel::onEvent,
                            onCardClick = { item ->
                                navigator.push(MediaDetailScreen(item.toMediaPreview()))
                            },
                            onLeaveClick = { screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(true)) }
                        )
                    }

                    PartyStage.WAITING_OTHERS -> {
                        PartyWaitingOthersContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onLeaveClick = { screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(true)) }
                        )
                    }

                    PartyStage.MATCHED_UNANIMOUS -> {
                        PartyMatchCelebrationContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onCardClick = { item ->
                                navigator.push(MediaDetailScreen(item.toMediaPreview()))
                            },
                            onLeaveClick = { screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(true)) }
                        )
                    }

                    PartyStage.RESULTS -> {
                        PartyResultsContent(
                            state = state,
                            onEvent = screenModel::onEvent,
                            onCardClick = { item ->
                                navigator.push(MediaDetailScreen(item.toMediaPreview()))
                            },
                            onLeaveClick = { screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(true)) }
                        )
                    }
                }
            }
        }

        if (state.isLeaveConfirmVisible) {
            val roomDisplayCode = state.room?.displayCode.orEmpty()
            val dialogBg = if (isDark) Color(0xFF1A1C26) else Color.White
            val onBg = if (isDark) Color.White else Color(0xFF14161F)
            val secondary = if (isDark) Color(0xFF9EA5BA) else Color(0xFF5F6575)

            AlertDialog(
                onDismissRequest = { screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(false)) },
                containerColor = dialogBg,
                shape = RoundedCornerShape(22.dp),
                title = {
                    Text(
                        text = stringResource(Res.string.party_leave_confirm_title),
                        color = onBg,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = stringResource(Res.string.party_leave_confirm_message, roomDisplayCode),
                        color = secondary
                    )
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            screenModel.onEvent(PartyEvent.OnConfirmLeaveRoom)
                            if (initialRoomCode != null) {
                                navigator.pop()
                            }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = PartyAccentRose)
                    ) {
                        Text(
                            text = stringResource(Res.string.party_leave_confirm_button),
                            fontWeight = FontWeight.Bold
                        )
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { screenModel.onEvent(PartyEvent.OnSetLeaveConfirmVisible(false)) }
                    ) {
                        Text(
                            text = stringResource(Res.string.profile_cancel_button),
                            color = secondary
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun PartyAmbientBackdrop(
    stage: PartyStage,
    dragProgress: Float,
    isDark: Boolean
) {
    val leftGlowAlpha = if (stage == PartyStage.SWIPING) (-dragProgress).coerceIn(0f, 1f) else 0f
    val rightGlowAlpha = if (stage == PartyStage.SWIPING) dragProgress.coerceIn(0f, 1f) else 0f
    val emeraldGlow = PartyAccentEmerald
    val roseGlow = PartyAccentRose

    Canvas(modifier = Modifier.fillMaxSize()) {
        val topLeftCenter = Offset(size.width * 0.16f, size.height * 0.08f)
        val topRightCenter = Offset(size.width * 0.88f, size.height * 0.24f)
        val bottomCenter = Offset(size.width * 0.50f, size.height * 0.88f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    PartyAccentIndigo.copy(alpha = if (isDark) 0.22f else 0.11f),
                    Color.Transparent
                ),
                center = topLeftCenter,
                radius = size.width * 0.72f
            ),
            center = topLeftCenter,
            radius = size.width * 0.72f
        )

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    PartyAccentDeepBlue.copy(alpha = if (isDark) 0.20f else 0.09f),
                    Color.Transparent
                ),
                center = topRightCenter,
                radius = size.width * 0.65f
            ),
            center = topRightCenter,
            radius = size.width * 0.65f
        )

        val reactiveAlpha = when {
            rightGlowAlpha > 0.03f -> (if (isDark) 0.22f else 0.14f) * rightGlowAlpha
            leftGlowAlpha > 0.03f -> (if (isDark) 0.20f else 0.13f) * leftGlowAlpha
            stage == PartyStage.MATCHED_UNANIMOUS -> if (isDark) 0.22f else 0.12f
            stage == PartyStage.RESULTS -> if (isDark) 0.15f else 0.08f
            else -> if (isDark) 0.12f else 0.06f
        }
        val reactiveColor = when {
            rightGlowAlpha > 0.03f -> emeraldGlow
            leftGlowAlpha > 0.03f -> roseGlow
            stage == PartyStage.MATCHED_UNANIMOUS -> emeraldGlow
            else -> PartyAccentIndigo
        }
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    reactiveColor.copy(alpha = reactiveAlpha),
                    Color.Transparent
                ),
                center = bottomCenter,
                radius = size.width * 0.78f
            ),
            center = bottomCenter,
            radius = size.width * 0.78f
        )
    }
}
