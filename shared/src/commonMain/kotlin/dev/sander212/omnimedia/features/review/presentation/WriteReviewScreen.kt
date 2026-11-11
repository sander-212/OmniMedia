package dev.sander212.omnimedia.features.review.presentation

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

data class WriteReviewScreen(
    val mediaPreview: MediaPreview,
    val releaseYear: String = "",
    val initialRating: Int? = null,
    val initialText: String? = null,
    val initialSpoilers: Boolean? = null
) : Screen {

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<WriteReviewScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(Unit) {
            screenModel.onEvent(
                WriteReviewEvent.OnInit(
                    mediaPreview = mediaPreview,
                    releaseYear = releaseYear,
                    initialRating = initialRating,
                    initialText = initialText,
                    initialSpoilers = initialSpoilers
                )
            )
        }

        LaunchedEffect(state.isSuccess) {
            if (state.isSuccess) {
                navigator.pop()
            }
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1A1A1A) else Color(0xFFF2F2F7)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFF8E8E93) else Color(0xFF666666)
        val primaryBlue = Color(0xFF4E66A6)

        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current
        val interactionSource = remember { MutableInteractionSource() }

        val hideKeyboard = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .statusBarsPadding()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) { hideKeyboard() }
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
        ) {
            Spacer(modifier = Modifier.height(16.dp))

            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(cardColor)
                        .clickable {
                            hideKeyboard()
                            navigator.pop()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                        contentDescription = "Back",
                        tint = onBgColor,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Text(
                    text = if (!initialText.isNullOrBlank()) {
                        stringResource(Res.string.review_edit_title)
                    } else {
                        stringResource(Res.string.review_write_title)
                    },
                    color = onBgColor,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.size(40.dp))
            }

            Spacer(modifier = Modifier.height(28.dp))

            // Movie Title + Year
            val titleWithYear = if (releaseYear.isNotBlank()) {
                "${mediaPreview.title} ($releaseYear)"
            } else {
                mediaPreview.title
            }
            Text(
                text = titleWithYear,
                color = onBgColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = 30.sp
            )

            Spacer(modifier = Modifier.height(20.dp))

            // RATING (1 TO 10)
            Text(
                text = stringResource(Res.string.review_rating_label),
                color = secondaryTextColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 0.8.sp
            )

            Spacer(modifier = Modifier.height(12.dp))

            RatingNumberSelector(
                selectedRating = state.selectedRating,
                onRatingSelected = { rating ->
                    hideKeyboard()
                    screenModel.onEvent(WriteReviewEvent.OnRatingSelected(rating))
                }
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Review Text Input Box
            OutlinedTextField(
                value = state.reviewText,
                onValueChange = { screenModel.onEvent(WriteReviewEvent.OnReviewTextChanged(it)) },
                placeholder = {
                    Text(
                        text = stringResource(Res.string.review_hint),
                        color = secondaryTextColor.copy(alpha = 0.7f),
                        fontSize = 15.sp
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp),
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = cardColor,
                    unfocusedContainerColor = cardColor,
                    disabledContainerColor = cardColor,
                    focusedBorderColor = primaryBlue.copy(alpha = 0.6f),
                    unfocusedBorderColor = Color.Transparent,
                    disabledBorderColor = Color.Transparent,
                    focusedTextColor = onBgColor,
                    unfocusedTextColor = onBgColor,
                    cursorColor = primaryBlue
                )
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Contains spoilers checkbox row
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        hideKeyboard()
                        screenModel.onEvent(WriteReviewEvent.OnToggleSpoilers(!state.containsSpoilers))
                    }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val checkboxBg = if (state.containsSpoilers) primaryBlue else cardColor
                val checkboxBorder = if (state.containsSpoilers) primaryBlue else if (isDark) Color(0xFF333336) else Color(0xFFCCCCCC)

                Box(
                    modifier = Modifier
                        .size(22.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(checkboxBg)
                        .border(1.5.dp, checkboxBorder, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.containsSpoilers) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = stringResource(Res.string.review_contains_spoilers),
                    color = secondaryTextColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (state.error != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = state.error ?: "",
                    color = Color(0xFFE53935),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Publish Review / Save Rating Button
            Button(
                onClick = {
                    hideKeyboard()
                    screenModel.onEvent(WriteReviewEvent.OnPublishClicked)
                },
                enabled = !state.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(containerColor = primaryBlue)
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.dp
                    )
                } else {
                    val buttonLabel = if (state.reviewText.isBlank()) {
                        stringResource(Res.string.review_save_rating_button)
                    } else {
                        stringResource(Res.string.review_publish_button)
                    }
                    Text(
                        text = buttonLabel,
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
fun RatingNumberSelector(
    selectedRating: Int?,
    onRatingSelected: (Int) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val unselectedBg = if (isDark) Color(0xFF1A1A1A) else Color(0xFFF0F0F5)
    val unselectedBorder = if (isDark) Color(0xFF2C2C2E) else Color(0xFFDDDDDD)
    val unselectedText = if (isDark) Color.White else Color.Black

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (enabled) 1f else 0.38f),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        for (num in 1..10) {
            val isSelected = enabled && selectedRating == num
            val activeColor = when {
                num >= 7 -> Color(0xFF1DB954)
                num >= 5 -> Color(0xFFF59E0B)
                else -> Color(0xFFE53935)
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .aspectRatio(1f)
                    .clip(CircleShape)
                    .background(if (isSelected) activeColor else unselectedBg, CircleShape)
                    .border(
                        width = 1.dp,
                        color = if (isSelected) activeColor else unselectedBorder,
                        shape = CircleShape
                    )
                    .clickable(enabled = enabled) { onRatingSelected(num) },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = num.toString(),
                    color = if (isSelected) Color.White else unselectedText,
                    fontSize = if (num == 10) 11.sp else 12.sp,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
