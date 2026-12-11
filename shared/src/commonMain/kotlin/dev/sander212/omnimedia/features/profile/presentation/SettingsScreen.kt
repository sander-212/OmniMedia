package dev.sander212.omnimedia.features.profile.presentation

import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.core.ui.components.OmniOutlinedTextField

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
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.rounded.WarningAmber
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
import cafe.adriel.voyager.koin.koinScreenModel
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import dev.sander212.omnimedia.core.ui.utils.mapErrorMessage
import dev.sander212.omnimedia.features.auth.presentation.welcome.WelcomeScreen
import dev.sander212.omnimedia.features.auth.presentation.welcome.rememberPlatformGoogleSignInLauncher
import dev.sander212.omnimedia.features.importer.presentation.ImportScreen
import dev.sander212.omnimedia.features.profile.presentation.components.EditProfileDialog
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource

class SettingsScreen : Screen {
    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = koinScreenModel<SettingsScreenModel>()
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

        if (state.isDeleteAccountDialogVisible) {
            DeleteAccountDialog(state = state, onEvent = screenModel::onEvent)
        }

        if (state.isPasswordChangedSuccess) {
            AlertDialog(
                onDismissRequest = { screenModel.onEvent(SettingsEvent.OnDismissPasswordSuccess) },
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
                    TextButton(onClick = { screenModel.onEvent(SettingsEvent.OnDismissPasswordSuccess) }) {
                        Text(
                            text = stringResource(Res.string.common_ok),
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
                OmniBackButton(onClick = { navigator.pop() })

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
                        .clickable { screenModel.onEvent(SettingsEvent.OnEditProfileClicked) }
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
                            .clickable { screenModel.onEvent(SettingsEvent.OnChangePasswordClicked) }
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
                        .clickable { navigator.push(ImportScreen()) }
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
                        .clickable { screenModel.onEvent(SettingsEvent.OnSignOutClicked) }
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

                HorizontalDivider(
                    color = dividerColor,
                    thickness = 1.dp
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { screenModel.onEvent(SettingsEvent.OnDeleteAccountClicked) }
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(Res.string.settings_delete_account),
                        color = dangerColor,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Outlined.DeleteForever,
                        contentDescription = null,
                        tint = dangerColor,
                        modifier = Modifier.size(22.dp)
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
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit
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
        onDismissRequest = {
            if (!state.isSavingPassword) onEvent(SettingsEvent.OnDismissPasswordDialog)
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !state.isSavingPassword,
            dismissOnClickOutside = !state.isSavingPassword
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
                    onValueChange = { onEvent(SettingsEvent.OnCurrentPasswordChanged(it)) },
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
                    onValueChange = { onEvent(SettingsEvent.OnNewPasswordChanged(it)) },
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
                    onValueChange = { onEvent(SettingsEvent.OnConfirmNewPasswordChanged(it)) },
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
                            onEvent(SettingsEvent.OnDismissPasswordDialog)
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
                            onEvent(SettingsEvent.OnSubmitChangePasswordClicked)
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
    OmniOutlinedTextField(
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

@Composable
private fun DeleteAccountDialog(
    state: SettingsState,
    onEvent: (SettingsEvent) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val dialogBg = if (isDark) Color(0xFF1E1E1E) else Color(0xFFFFFFFF)
    val textColor = if (isDark) Color.White else Color.Black
    val fieldBgColor = if (isDark) Color(0xFF2A2A2A) else Color(0xFFF5F5F5)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
    val dangerColor = Color(0xFFE53935)

    var showPassword by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }

    val googleReauthLauncher = rememberPlatformGoogleSignInLauncher(
        serverClientId = "739436355210-98m1aoj32ejbq9vif46ad8n0u3m4hg6l.apps.googleusercontent.com",
        onSuccess = { account ->
            onEvent(SettingsEvent.OnConfirmDeleteAccountWithGoogle(account.idToken, account.accessToken))
        },
        onError = { errorMsg ->
            onEvent(SettingsEvent.OnDeleteAccountReauthError(errorMsg))
        },
        onCancel = {
            // User cancelled Google confirmation — keep dialog open safely without deleting anything.
        }
    )

    Dialog(
        onDismissRequest = {
            if (!state.isDeletingAccount) {
                onEvent(SettingsEvent.OnDismissDeleteAccountDialog)
            }
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !state.isDeletingAccount,
            dismissOnClickOutside = !state.isDeletingAccount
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(dangerColor.copy(alpha = if (isDark) 0.2f else 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = dangerColor,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Text(
                        text = stringResource(Res.string.settings_delete_account_title),
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp,
                        color = textColor
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                Text(
                    text = stringResource(Res.string.settings_delete_account_warning),
                    color = secondaryText,
                    fontSize = 14.sp,
                    lineHeight = 20.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (state.isEmailPasswordUser) {
                    Text(
                        text = stringResource(Res.string.settings_delete_account_password_label),
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        color = textColor,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                    PasswordField(
                        value = state.deleteAccountPassword,
                        onValueChange = { onEvent(SettingsEvent.OnDeleteAccountPasswordChanged(it)) },
                        isVisible = showPassword,
                        onToggleVisibility = { showPassword = !showPassword },
                        fieldBgColor = fieldBgColor,
                        textColor = textColor,
                        secondaryText = secondaryText,
                        primaryBlue = dangerColor,
                        imeAction = ImeAction.Done,
                        onDone = { hideKeyboard() }
                    )
                } else {
                    Text(
                        text = stringResource(Res.string.settings_delete_account_google_note),
                        color = secondaryText,
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    )
                }

                if (state.deleteAccountError != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = mapErrorMessage(state.deleteAccountError),
                        color = dangerColor,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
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
                            onEvent(SettingsEvent.OnDismissDeleteAccountDialog)
                        },
                        enabled = !state.isDeletingAccount,
                        colors = ButtonDefaults.textButtonColors(contentColor = secondaryText),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.profile_cancel_button),
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = {
                            hideKeyboard()
                            if (state.isEmailPasswordUser) {
                                onEvent(SettingsEvent.OnConfirmDeleteAccountWithPassword)
                            } else {
                                googleReauthLauncher.launch()
                            }
                        },
                        enabled = !state.isDeletingAccount && (!state.isEmailPasswordUser || state.deleteAccountPassword.isNotBlank()),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = dangerColor,
                            disabledContainerColor = dangerColor.copy(alpha = 0.4f)
                        ),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        if (state.isDeletingAccount) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(Res.string.settings_delete_account_confirm),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
