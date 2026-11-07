package dev.sander212.omnimedia.features.profile.presentation

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.koin.getScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.utils.mapErrorMessage
import dev.sander212.omnimedia.features.auth.presentation.welcome.WelcomeScreen
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

class SettingsScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = getScreenModel<ProfileScreenModel>()
        val state by screenModel.state.collectAsState()

        LaunchedEffect(state.isLoggedOut) {
            if (state.isLoggedOut) {
                navigator.replaceAll(WelcomeScreen())
            }
        }

        val isDark = isSystemInDarkTheme()
        val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
        val cardColor = if (isDark) Color(0xFF1A1A1A) else Color(0xFFFFFFFF)
        val onBgColor = if (isDark) Color.White else Color.Black
        val secondaryTextColor = if (isDark) Color(0xFF8E8E93) else Color(0xFF666666)
        val dividerColor = if (isDark) Color(0xFF28282A) else Color(0xFFEEEEEE)
        val dangerColor = Color(0xFFE53935)
        val primaryBlue = Color(0xFF5A75B3)

        if (state.isEditingProfile) {
            EditProfileDialog(state = state, onEvent = screenModel::onEvent)
        }

        if (state.isChangingPassword) {
            ChangePasswordDialog(state = state, onEvent = screenModel::onEvent)
        }

        if (state.isPasswordChangedSuccess) {
            AlertDialog(
                onDismissRequest = { screenModel.onEvent(ProfileEvent.OnDismissPasswordSuccess) },
                containerColor = cardColor,
                titleContentColor = onBgColor,
                textContentColor = secondaryTextColor,
                title = {
                    Text(
                        text = stringResource(Res.string.settings_change_password),
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(text = stringResource(Res.string.settings_password_changed_success))
                },
                confirmButton = {
                    TextButton(onClick = { screenModel.onEvent(ProfileEvent.OnDismissPasswordSuccess) }) {
                        Text(
                            text = "OK",
                            color = primaryBlue,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(bgColor)
                .statusBarsPadding()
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
                        .clickable { navigator.pop() },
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
                    text = stringResource(Res.string.settings_title),
                    color = onBgColor,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.size(40.dp))
            }

            Spacer(modifier = Modifier.height(32.dp))

            // ACCOUNT SECTION
            SettingsSectionHeader(
                title = stringResource(Res.string.settings_section_account),
                color = secondaryTextColor
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
            ) {
                // Edit Profile
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { screenModel.onEvent(ProfileEvent.OnEditProfileClicked) }
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(Res.string.settings_edit_profile),
                            color = onBgColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = stringResource(Res.string.settings_edit_profile_subtitle),
                            color = secondaryTextColor,
                            fontSize = 13.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                // Change Password (only for Email & Password users, NOT Google users)
                if (state.isEmailPasswordUser) {
                    HorizontalDivider(
                        color = dividerColor,
                        thickness = 1.dp
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { screenModel.onEvent(ProfileEvent.OnChangePasswordClicked) }
                            .padding(horizontal = 18.dp, vertical = 18.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.settings_change_password),
                            color = onBgColor,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = null,
                            tint = secondaryTextColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // PREFERENCES SECTION
            SettingsSectionHeader(
                title = stringResource(Res.string.settings_section_preferences),
                color = secondaryTextColor
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { /* Placeholder for Simkl / AniList Sync */ }
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.settings_sync_title),
                        color = onBgColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = secondaryTextColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            // DANGER ZONE SECTION
            SettingsSectionHeader(
                title = stringResource(Res.string.settings_section_danger_zone),
                color = secondaryTextColor
            )
            Spacer(modifier = Modifier.height(10.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(cardColor)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { screenModel.onEvent(ProfileEvent.OnSignOutClicked) }
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.settings_sign_out),
                        color = dangerColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                        contentDescription = null,
                        tint = dangerColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun SettingsSectionHeader(
    title: String,
    color: Color
) {
    Text(
        text = title,
        color = color,
        fontSize = 12.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        modifier = Modifier.padding(start = 4.dp)
    )
}

@Composable
fun ChangePasswordDialog(
    state: ProfileState,
    onEvent: (ProfileEvent) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val primaryBlue = Color(0xFF5A75B3)
    val dialogBg = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val textColor = if (isDark) Color.White else Color.Black
    val fieldBgColor = if (isDark) Color(0xFF2A2A2A) else Color(0xFFF5F5F5)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF888888)
    val errorColor = Color(0xFFE53935)

    var showCurrentPassword by remember { mutableStateOf(false) }
    var showNewPassword by remember { mutableStateOf(false) }
    var showConfirmPassword by remember { mutableStateOf(false) }

    val interactionSource = remember { MutableInteractionSource() }

    Dialog(
        onDismissRequest = { onEvent(ProfileEvent.OnDismissPasswordDialog) },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        val keyboardController = LocalSoftwareKeyboardController.current
        val focusManager = LocalFocusManager.current

        val hideKeyboard: () -> Unit = {
            focusManager.clearFocus(force = true)
            keyboardController?.hide()
        }

        Card(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clickable(
                    interactionSource = interactionSource,
                    indication = null
                ) { hideKeyboard() },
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
                    text = stringResource(Res.string.settings_change_password),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 22.sp,
                    color = textColor,
                    modifier = Modifier.padding(bottom = 20.dp)
                )

                // Current Password
                Text(
                    text = stringResource(Res.string.settings_current_password),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
                PasswordField(
                    value = state.currentPassword,
                    onValueChange = { onEvent(ProfileEvent.OnCurrentPasswordChanged(it)) },
                    isVisible = showCurrentPassword,
                    onToggleVisibility = { showCurrentPassword = !showCurrentPassword },
                    fieldBgColor = fieldBgColor,
                    textColor = textColor,
                    secondaryText = secondaryText,
                    primaryBlue = primaryBlue,
                    imeAction = ImeAction.Next,
                    onDone = {}
                )

                Spacer(modifier = Modifier.height(14.dp))

                // New Password
                Text(
                    text = stringResource(Res.string.settings_new_password),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
                PasswordField(
                    value = state.newPassword,
                    onValueChange = { onEvent(ProfileEvent.OnNewPasswordChanged(it)) },
                    isVisible = showNewPassword,
                    onToggleVisibility = { showNewPassword = !showNewPassword },
                    fieldBgColor = fieldBgColor,
                    textColor = textColor,
                    secondaryText = secondaryText,
                    primaryBlue = primaryBlue,
                    imeAction = ImeAction.Next,
                    onDone = {}
                )

                Spacer(modifier = Modifier.height(14.dp))

                // Confirm New Password
                Text(
                    text = stringResource(Res.string.settings_confirm_new_password),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = textColor,
                    modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                )
                PasswordField(
                    value = state.confirmNewPassword,
                    onValueChange = { onEvent(ProfileEvent.OnConfirmNewPasswordChanged(it)) },
                    isVisible = showConfirmPassword,
                    onToggleVisibility = { showConfirmPassword = !showConfirmPassword },
                    fieldBgColor = fieldBgColor,
                    textColor = textColor,
                    secondaryText = secondaryText,
                    primaryBlue = primaryBlue,
                    imeAction = ImeAction.Done,
                    onDone = { hideKeyboard() }
                )

                if (state.passwordError != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = mapErrorMessage(state.passwordError),
                        color = errorColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = {
                            hideKeyboard()
                            onEvent(ProfileEvent.OnDismissPasswordDialog)
                        },
                        enabled = !state.isSavingPassword,
                        colors = ButtonDefaults.textButtonColors(
                            contentColor = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
                        ),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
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
                            onEvent(ProfileEvent.OnSubmitChangePasswordClicked)
                        },
                        enabled = !state.isSavingPassword,
                        colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        if (state.isSavingPassword) {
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

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    isVisible: Boolean,
    onToggleVisibility: () -> Unit,
    fieldBgColor: Color,
    textColor: Color,
    secondaryText: Color,
    primaryBlue: Color,
    imeAction: ImeAction,
    onDone: () -> Unit
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        visualTransformation = if (isVisible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (isVisible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                    contentDescription = null,
                    tint = secondaryText
                )
            }
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = fieldBgColor,
            unfocusedContainerColor = fieldBgColor,
            disabledContainerColor = fieldBgColor,
            focusedBorderColor = primaryBlue,
            unfocusedBorderColor = Color.Transparent,
            disabledBorderColor = Color.Transparent,
            focusedTextColor = textColor,
            unfocusedTextColor = textColor,
            cursorColor = primaryBlue
        )
    )
}
