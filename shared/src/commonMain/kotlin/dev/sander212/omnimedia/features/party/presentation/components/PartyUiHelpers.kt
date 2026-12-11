package dev.sander212.omnimedia.features.party.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.features.party.domain.model.PartyErrorCode
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

internal val PartyAccentIndigo = Color(0xFF4C68A6)
internal val PartyAccentDeepBlue = Color(0xFF3A5387)
internal val PartyAccentEmerald: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFF34D399) else Color(0xFF047857)
internal val PartyAccentRose: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFFF87171) else Color(0xFFD92D4B)
internal val PartyAccentGold: Color
    @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFBBF24) else Color(0xFFB45309)

internal val PartyAvatarPalette = listOf(
    Color(0xFF475C8F),
    Color(0xFF6B4249),
    Color(0xFF3A5C44),
    Color(0xFF6A4E85),
    Color(0xFF3B6A7A),
    Color(0xFF8A6238),
    Color(0xFF7B4362),
    Color(0xFF46695F)
)

internal fun partyAvatarFallbackColor(uid: String): Color {
    val idx = abs(uid.hashCode()) % PartyAvatarPalette.size
    return PartyAvatarPalette[idx]
}

@Composable
internal fun PartyAvatarCircle(
    uid: String,
    username: String,
    avatarUrl: String,
    size: Dp = 56.dp,
    borderColor: Color? = null,
    borderWidth: Dp = 2.dp,
    modifier: Modifier = Modifier
) {
    val fallbackBg = partyAvatarFallbackColor(uid)
    val initial = username.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val hasRealPhoto = avatarUrl.isNotBlank() && !avatarUrl.contains("ui-avatars.com")

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(fallbackBg)
            .then(
                if (borderColor != null) {
                    Modifier.border(borderWidth, borderColor, CircleShape)
                } else {
                    Modifier
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initial,
            color = Color.White,
            fontSize = (size.value * 0.36f).sp,
            fontWeight = FontWeight.Bold
        )
        if (hasRealPhoto) {
            AsyncImage(
                model = avatarUrl,
                contentDescription = username,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(CircleShape)
            )
        }
    }
}

@Composable
internal fun PartyTopBar(
    title: String,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailingContent: @Composable (() -> Unit)? = null
) {
    val isDark = isSystemInDarkTheme()
    val onBgColor = if (isDark) Color.White else Color(0xFF14161F)
    val btnBg = if (isDark) Color(0xFF1E212D) else Color.White
    val btnBorder = if (isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        OmniBackButton(
            onClick = onBackClick,
            containerColor = btnBg,
            contentColor = onBgColor,
            borderColor = btnBorder
        )

        Text(
            text = title,
            color = onBgColor,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp
        )

        if (trailingContent != null) {
            trailingContent()
        } else {
            Spacer(modifier = Modifier.size(40.dp))
        }
    }
}

@Composable
internal fun resolvePartyErrorMessage(errorCode: PartyErrorCode): String {
    return when (errorCode) {
        PartyErrorCode.INVALID_CODE -> stringResource(Res.string.party_error_invalid_code)
        PartyErrorCode.ROOM_NOT_FOUND -> stringResource(Res.string.party_error_room_not_found)
        PartyErrorCode.ROOM_FULL -> stringResource(Res.string.party_error_room_full)
        PartyErrorCode.ROOM_CLOSED -> stringResource(Res.string.party_error_room_closed)
        PartyErrorCode.DECK_EMPTY -> stringResource(Res.string.party_error_deck_empty)
        PartyErrorCode.NETWORK_ERROR -> stringResource(Res.string.error_network)
        PartyErrorCode.NOT_AUTHENTICATED,
        PartyErrorCode.UNKNOWN -> stringResource(Res.string.error_unknown)
    }
}

internal fun resolvePartyGenreColor(genreId: Int): Color {
    return when (genreId) {
        28, 10759 -> Color(0xFFD32F2F)
        12 -> Color(0xFFF57C00)
        16 -> Color(0xFF2E7D32)
        35 -> Color(0xFFF57F17)
        80 -> Color(0xFF1565C0)
        99 -> Color(0xFF6A1B9A)
        18 -> Color(0xFF00838F)
        10751 -> Color(0xFF0277BD)
        14 -> Color(0xFF4527A0)
        36 -> Color(0xFF6D4C41)
        27 -> Color(0xFFE55353)
        10402 -> Color(0xFFC2185B)
        9648 -> Color(0xFF3949AB)
        10749 -> Color(0xFFD84315)
        878, 10765 -> Color(0xFF00897B)
        53 -> Color(0xFF546E7A)
        10752, 10768 -> Color(0xFF558B2F)
        37 -> Color(0xFF8D6E63)
        10762 -> Color(0xFFE91E63)
        else -> PartyAccentIndigo
    }
}

internal fun partyPrimaryGradient(): Brush =
    Brush.horizontalGradient(listOf(PartyAccentIndigo, PartyAccentDeepBlue))
