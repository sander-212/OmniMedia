package dev.sander212.omnimedia.features.party.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sander212.omnimedia.core.ui.components.OmniBasicTextField
import dev.sander212.omnimedia.features.party.domain.model.PartyRoomCodeFormatter
import dev.sander212.omnimedia.features.party.presentation.PartyEvent
import dev.sander212.omnimedia.features.party.presentation.PartyState
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun PartyEntryContent(
    state: PartyState,
    onEvent: (PartyEvent) -> Unit,
    onBackClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val cardBg = if (isDark) Color(0xFF161822).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.97f)
    val inputBg = if (isDark) Color(0xFF10121A) else Color(0xFFF2F4FA)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.09f) else Color.Black.copy(alpha = 0.07f)
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val secondaryText = if (isDark) Color(0xFF9399AD) else Color(0xFF636878)
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .pointerInput(Unit) {
                detectTapGestures(onTap = {
                    focusManager.clearFocus()
                    keyboardController?.hide()
                })
            }
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 32.dp)
    ) {
        PartyTopBar(
            title = stringResource(Res.string.party_mode_title),
            onBackClick = onBackClick
        )

        Spacer(modifier = Modifier.height(14.dp))

        // Error or Room Closed Banner
        val bannerText = when {
            state.errorCode != null -> resolvePartyErrorMessage(state.errorCode)
            state.roomClosedNotice -> stringResource(Res.string.party_room_closed_message)
            else -> null
        }
        AnimatedVisibility(visible = bannerText != null) {
            if (bannerText != null) {
                val accent = if (state.errorCode != null) PartyAccentRose else PartyAccentIndigo
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(accent.copy(alpha = if (isDark) 0.16f else 0.11f))
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = bannerText,
                        color = if (isDark) Color.White else onBgColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        lineHeight = 18.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .clickable { onEvent(PartyEvent.OnDismissError) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // Section 1: Start a New Party
        Text(
            text = stringResource(Res.string.party_start_new_section),
            color = onBgColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (!isDark) {
                        Modifier.shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(22.dp),
                            spotColor = PartyAccentIndigo.copy(alpha = 0.12f)
                        )
                    } else Modifier
                )
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, borderColor, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PartyAccentIndigo.copy(alpha = if (isDark) 0.20f else 0.13f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Groups,
                        contentDescription = null,
                        tint = PartyAccentIndigo,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                    text = stringResource(Res.string.party_host_card_title),
                    color = onBgColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = stringResource(Res.string.party_host_card_desc),
                color = secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            val isBusy = state.isCreatingRoom || state.isJoiningRoom
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .shadow(
                        elevation = if (isDark) 0.dp else 8.dp,
                        shape = RoundedCornerShape(26.dp),
                        spotColor = PartyAccentDeepBlue.copy(alpha = 0.35f)
                    )
                    .clip(RoundedCornerShape(26.dp))
                    .background(partyPrimaryGradient())
                    .clickable(enabled = !isBusy) {
                        focusManager.clearFocus()
                        keyboardController?.hide()
                        onEvent(PartyEvent.OnCreateRoom)
                    },
                contentAlignment = Alignment.Center
            ) {
                if (state.isCreatingRoom) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.4.dp,
                        modifier = Modifier.size(22.dp)
                    )
                } else {
                    Text(
                        text = stringResource(Res.string.party_create_room_button),
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // OR Divider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = borderColor
            )
            Text(
                text = stringResource(Res.string.party_or_divider),
                color = secondaryText,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
            HorizontalDivider(
                modifier = Modifier.weight(1f),
                thickness = 1.dp,
                color = borderColor
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Section 2: Join with Code
        Text(
            text = stringResource(Res.string.party_join_section),
            color = onBgColor,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (!isDark) {
                        Modifier.shadow(
                            elevation = 8.dp,
                            shape = RoundedCornerShape(22.dp),
                            spotColor = Color.Black.copy(alpha = 0.06f)
                        )
                    } else Modifier
                )
                .clip(RoundedCornerShape(22.dp))
                .background(cardBg)
                .border(1.dp, borderColor, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Text(
                text = stringResource(Res.string.party_join_card_title),
                color = onBgColor,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(Res.string.party_join_card_desc),
                color = secondaryText,
                fontSize = 14.sp,
                lineHeight = 20.sp
            )

            Spacer(modifier = Modifier.height(18.dp))

            var isCodeFocused by remember { mutableStateOf(false) }
            val canSubmitCode = PartyRoomCodeFormatter.isValidCode(state.joinCodeInput) &&
                !state.isJoiningRoom && !state.isCreatingRoom

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(inputBg)
                        .border(
                            width = if (isCodeFocused) 1.4.dp else 1.dp,
                            color = if (isCodeFocused) PartyAccentIndigo else borderColor,
                            shape = RoundedCornerShape(25.dp)
                        )
                        .padding(horizontal = 18.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (state.joinCodeInput.isEmpty()) {
                        Text(
                            text = "X7K-9P2",
                            color = secondaryText.copy(alpha = 0.65f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp
                        )
                    }
                    OmniBasicTextField(
                        value = state.joinCodeInput,
                        onValueChange = { onEvent(PartyEvent.OnJoinCodeChanged(it)) },
                        valueFilter = { raw ->
                            PartyRoomCodeFormatter.formatDisplay(raw)
                        },
                        singleLine = true,
                        textStyle = TextStyle(
                            color = onBgColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.4.sp
                        ),
                        cursorBrush = SolidColor(PartyAccentIndigo),
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Go
                        ),
                        keyboardActions = KeyboardActions(
                            onGo = {
                                focusManager.clearFocus()
                                keyboardController?.hide()
                                onEvent(PartyEvent.OnJoinRoomClicked)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { isCodeFocused = it.isFocused }
                    )
                }

                Box(
                    modifier = Modifier
                        .height(50.dp)
                        .clip(RoundedCornerShape(25.dp))
                        .background(
                            if (canSubmitCode || state.isJoiningRoom) {
                                partyPrimaryGradient()
                            } else {
                                SolidColor(PartyAccentIndigo.copy(alpha = if (isDark) 0.35f else 0.40f))
                            }
                        )
                        .clickable(enabled = !state.isJoiningRoom && !state.isCreatingRoom) {
                            focusManager.clearFocus()
                            keyboardController?.hide()
                            onEvent(PartyEvent.OnJoinRoomClicked)
                        }
                        .padding(horizontal = 26.dp),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.isJoiningRoom) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        Text(
                            text = stringResource(Res.string.party_join_button),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
