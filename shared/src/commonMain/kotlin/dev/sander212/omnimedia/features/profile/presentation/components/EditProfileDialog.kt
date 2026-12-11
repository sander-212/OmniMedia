@file:OptIn(ExperimentalLayoutApi::class)

package dev.sander212.omnimedia.features.profile.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.OmniOutlinedTextField
import dev.sander212.omnimedia.core.ui.utils.mapErrorMessage
import dev.sander212.omnimedia.features.profile.presentation.SettingsEvent
import dev.sander212.omnimedia.features.profile.presentation.SettingsState
import io.github.vinceglb.filekit.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.core.PickerMode
import io.github.vinceglb.filekit.core.PickerType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

@Composable
fun EditProfileDialog(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit
) {
    val coroutineScope = rememberCoroutineScope()
    val isDark = isSystemInDarkTheme()
    val primaryBlue = Color(0xFF5A75B3)
    val dialogBg = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val textColor = if (isDark) Color.White else Color.Black
    val fieldBgColor = if (isDark) Color(0xFF2A2A2A) else Color(0xFFF5F5F5)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF888888)
    val borderColor = if (isDark) Color(0xFF33333A) else Color(0xFFE0E0E5)
    val errorColor = Color(0xFFE53935)

    val interactionSource = remember { MutableInteractionSource() }
    val isBusy = state.isSavingChanges || state.isProcessingAvatar || state.isApplyingCrop

    val imagePicker = rememberFilePickerLauncher(
        type = PickerType.Image,
        mode = PickerMode.Single,
        title = stringResource(Res.string.profile_edit_avatar_title)
    ) { file ->
        file?.let { picked ->
            coroutineScope.launch {
                val readResult = runCatching {
                    withContext(Dispatchers.Default) {
                        val sizeBytes = runCatching { picked.getSize() }.getOrNull()
                        if (sizeBytes != null && sizeBytes <= 0L) {
                            throw IllegalArgumentException("Avatar decode failed")
                        }
                        if (sizeBytes != null && sizeBytes > 25L * 1024L * 1024L) {
                            throw IllegalArgumentException("Avatar decode failed")
                        }
                        picked.readBytes()
                    }
                }
                readResult.fold(
                    onSuccess = { bytes ->
                        if (bytes.isNotEmpty()) {
                            onEvent(SettingsEvent.OnRawAvatarPicked(bytes))
                        } else {
                            onEvent(SettingsEvent.OnAvatarPickError("Avatar decode failed"))
                        }
                    },
                    onFailure = { err ->
                        onEvent(SettingsEvent.OnAvatarPickError(err.message ?: "Avatar decode failed"))
                    }
                )
            }
        }
    }

    if (state.isAvatarCropperVisible && state.cropperPreview != null) {
        AvatarCropDialog(
            preview = state.cropperPreview,
            initialParams = state.cropperInitialParams,
            isApplying = state.isApplyingCrop,
            onPickAnotherPhoto = { imagePicker.launch() },
            onDismiss = { onEvent(SettingsEvent.OnDismissAvatarCropper) },
            onConfirm = { params -> onEvent(SettingsEvent.OnConfirmAvatarCrop(params)) }
        )
    }

    Dialog(
        onDismissRequest = {
            if (!state.isSavingChanges) {
                onEvent(SettingsEvent.OnDismissEditDialog)
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !state.isSavingChanges,
            dismissOnClickOutside = !state.isSavingChanges
        )
    ) {
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current

        val hideKeyboard: () -> Unit = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }

        Card(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 760.dp)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) {
                    hideKeyboard()
                },
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = dialogBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
            ) {
                Text(
                    text = stringResource(Res.string.profile_edit_title),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    color = textColor,
                    modifier = Modifier.padding(bottom = 20.dp)
                )

                // Avatar preview circle
                Box(
                    modifier = Modifier
                        .size(122.dp)
                        .clip(CircleShape)
                        .border(2.dp, primaryBlue.copy(alpha = 0.45f), CircleShape)
                        .clickable(enabled = !isBusy) {
                            hideKeyboard()
                            imagePicker.launch()
                        }
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center
                ) {
                    if (state.croppedAvatarPreview != null) {
                        Image(
                            bitmap = state.croppedAvatarPreview,
                            contentDescription = stringResource(Res.string.profile_avatar_preview_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        AsyncImage(
                            model = state.avatarUrl,
                            contentDescription = stringResource(Res.string.profile_avatar_preview_cd),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = if (state.isProcessingAvatar) 0.6f else 0.34f)),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.isProcessingAvatar) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                color = Color.White,
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = stringResource(Res.string.profile_change_photo_cd),
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Avatar action buttons: Change photo + Center avatar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            hideKeyboard()
                            imagePicker.launch()
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoCamera,
                            contentDescription = null,
                            tint = primaryBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(Res.string.profile_change_photo_cd),
                            color = textColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (state.canCenterAvatar) {
                        OutlinedButton(
                            onClick = {
                                hideKeyboard()
                                onEvent(SettingsEvent.OnCenterAvatarClicked)
                            },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, primaryBlue.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CenterFocusStrong,
                                contentDescription = null,
                                tint = primaryBlue,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = stringResource(Res.string.profile_center_avatar_button),
                                color = primaryBlue,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = stringResource(Res.string.profile_nickname_label),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                OmniOutlinedTextField(
                    value = state.editUsername,
                    onValueChange = { onEvent(SettingsEvent.OnUsernameChanged(it)) },
                    valueFilter = { it.take(20) },
                    enabled = !state.isSavingChanges,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = { hideKeyboard() }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldBgColor,
                        unfocusedContainerColor = fieldBgColor,
                        disabledContainerColor = fieldBgColor,
                        focusedBorderColor = primaryBlue,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor,
                        disabledTextColor = secondaryText,
                        cursorColor = primaryBlue
                    )
                )
                Text(
                    text = "${state.editUsername.length} / 20",
                    color = secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, end = 4.dp),
                    textAlign = TextAlign.End
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(Res.string.profile_bio_label),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                OmniOutlinedTextField(
                    value = state.editBio,
                    onValueChange = { onEvent(SettingsEvent.OnBioChanged(it)) },
                    valueFilter = { it.take(300) },
                    enabled = !state.isSavingChanges,
                    placeholder = {
                        Text(
                            text = stringResource(Res.string.profile_bio_empty),
                            color = secondaryText.copy(alpha = 0.6f),
                            fontSize = 14.sp
                        )
                    },
                    singleLine = false,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(110.dp),
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = fieldBgColor,
                        unfocusedContainerColor = fieldBgColor,
                        disabledContainerColor = fieldBgColor,
                        focusedBorderColor = primaryBlue,
                        unfocusedBorderColor = Color.Transparent,
                        disabledBorderColor = Color.Transparent,
                        focusedTextColor = textColor,
                        unfocusedTextColor = textColor,
                        disabledTextColor = secondaryText,
                        cursorColor = primaryBlue
                    )
                )
                Text(
                    text = "${state.editBio.length} / 300",
                    color = secondaryText,
                    fontSize = 12.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, end = 4.dp),
                    textAlign = TextAlign.End
                )

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(Res.string.profile_edit_genres_label, state.editFavoriteGenreIds.size),
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 10.dp)
                )

                val isMaxReached = state.editFavoriteGenreIds.size >= 5

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    state.availableGenres.forEach { genreOption ->
                        val isSelected = state.editFavoriteGenreIds.contains(genreOption.id)
                        val isEnabled = !state.isSavingChanges && (isSelected || !isMaxReached)

                        Box(
                            modifier = Modifier
                                .alpha(if (isEnabled) 1f else 0.45f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(if (isSelected) primaryBlue else fieldBgColor)
                                .clickable(enabled = isEnabled) {
                                    hideKeyboard()
                                    onEvent(SettingsEvent.OnToggleFavoriteGenre(genreOption.id))
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = stringResource(genreOption.nameRes),
                                color = if (isSelected) Color.White else textColor,
                                fontSize = 13.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                if (state.editProfileError != null) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(errorColor.copy(alpha = if (isDark) 0.18f else 0.1f))
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = mapErrorMessage(state.editProfileError),
                            color = errorColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            lineHeight = 18.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            hideKeyboard()
                            onEvent(SettingsEvent.OnDismissEditDialog)
                        },
                        enabled = !state.isSavingChanges,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
                        ),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.profile_cancel_button),
                            fontWeight = FontWeight.Medium,
                            fontSize = 16.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            hideKeyboard()
                            onEvent(SettingsEvent.OnSaveChangesClicked)
                        },
                        enabled = !isBusy && state.editUsername.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp)
                    ) {
                        if (state.isSavingChanges) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(Res.string.profile_save_button),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
