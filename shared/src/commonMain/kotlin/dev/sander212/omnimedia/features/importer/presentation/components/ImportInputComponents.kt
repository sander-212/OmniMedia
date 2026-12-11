package dev.sander212.omnimedia.features.importer.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.core.ui.components.OmniOutlinedTextField
import dev.sander212.omnimedia.features.importer.domain.model.ImportInputMode
import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.presentation.ImportEvent
import dev.sander212.omnimedia.features.importer.presentation.ImportState
import dev.sander212.omnimedia.features.importer.presentation.ImportUiError
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import io.github.vinceglb.filekit.compose.rememberFilePickerLauncher
import io.github.vinceglb.filekit.core.PickerMode
import io.github.vinceglb.filekit.core.PickerType
import kotlinx.coroutines.launch
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.import_anilist_guide
import omnimedia.shared.generated.resources.import_category_auto
import omnimedia.shared.generated.resources.import_default_category_label
import omnimedia.shared.generated.resources.import_default_list_file_helper
import omnimedia.shared.generated.resources.import_default_list_label
import omnimedia.shared.generated.resources.import_default_list_paste_helper
import omnimedia.shared.generated.resources.import_error_commit_failed
import omnimedia.shared.generated.resources.import_error_empty_input
import omnimedia.shared.generated.resources.import_error_empty_list
import omnimedia.shared.generated.resources.import_error_file_parse
import omnimedia.shared.generated.resources.import_error_file_read_failed
import omnimedia.shared.generated.resources.import_error_file_too_large
import omnimedia.shared.generated.resources.import_error_network
import omnimedia.shared.generated.resources.import_error_no_matches
import omnimedia.shared.generated.resources.import_error_private
import omnimedia.shared.generated.resources.import_error_user_not_found
import omnimedia.shared.generated.resources.import_fetch_button
import omnimedia.shared.generated.resources.import_five_stars_favorite_desc
import omnimedia.shared.generated.resources.import_five_stars_favorite_label
import omnimedia.shared.generated.resources.import_imdb_file_guide
import omnimedia.shared.generated.resources.import_imdb_tip_imdb
import omnimedia.shared.generated.resources.import_imdb_tip_simkl
import omnimedia.shared.generated.resources.import_imdb_tip_trakt
import omnimedia.shared.generated.resources.import_letterboxd_csv_guide
import omnimedia.shared.generated.resources.import_letterboxd_rss_guide
import omnimedia.shared.generated.resources.import_letterboxd_tip_diary
import omnimedia.shared.generated.resources.import_letterboxd_tip_likes
import omnimedia.shared.generated.resources.import_letterboxd_tip_ratings
import omnimedia.shared.generated.resources.import_letterboxd_tip_watched
import omnimedia.shared.generated.resources.import_letterboxd_tip_watchlist
import omnimedia.shared.generated.resources.import_mal_username_guide
import omnimedia.shared.generated.resources.import_mal_xml_guide
import omnimedia.shared.generated.resources.import_match_list_button
import omnimedia.shared.generated.resources.import_mode_file
import omnimedia.shared.generated.resources.import_mode_rss
import omnimedia.shared.generated.resources.import_mode_username
import omnimedia.shared.generated.resources.import_paste_guide
import omnimedia.shared.generated.resources.import_paste_lines_detected
import omnimedia.shared.generated.resources.import_paste_placeholder
import omnimedia.shared.generated.resources.import_pick_file_button
import omnimedia.shared.generated.resources.import_pick_file_hint_any
import omnimedia.shared.generated.resources.import_pick_file_hint_csv
import omnimedia.shared.generated.resources.import_pick_file_hint_shikimori
import omnimedia.shared.generated.resources.import_pick_file_hint_xml
import omnimedia.shared.generated.resources.import_pick_file_title
import omnimedia.shared.generated.resources.import_shikimori_file_guide
import omnimedia.shared.generated.resources.import_shikimori_username_guide
import omnimedia.shared.generated.resources.import_username_label
import omnimedia.shared.generated.resources.import_username_placeholder_anilist
import omnimedia.shared.generated.resources.import_username_placeholder_letterboxd
import omnimedia.shared.generated.resources.import_username_placeholder_mal
import omnimedia.shared.generated.resources.import_username_placeholder_shikimori
import omnimedia.shared.generated.resources.library_list_dropped
import omnimedia.shared.generated.resources.library_list_favorites
import omnimedia.shared.generated.resources.library_list_plan_to_watch
import omnimedia.shared.generated.resources.library_list_watched
import omnimedia.shared.generated.resources.library_tab_anime
import omnimedia.shared.generated.resources.library_tab_movies
import omnimedia.shared.generated.resources.library_tab_series
import org.jetbrains.compose.resources.stringResource

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportInputContent(
    state: ImportState,
    onEvent: (ImportEvent) -> Unit,
    onBackClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
    val cardColor = if (isDark) Color(0xFF1E1E1E) else Color.White
    val fieldBg = if (isDark) Color(0xFF262626) else Color(0xFFF2F3F7)
    val onBgColor = if (isDark) Color.White else Color(0xFF111318)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666A73)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val accent = state.selectedSource.accentColor()
    val coroutineScope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current

    // Pass extensions = null so Android SAF opens with */* instead of MimeTypeMap's narrow
    // mappings (which grey out text/csv, application/xml, and application/octet-stream exports).
    val unsupportedBinaryExtensions = setOf(
        "png", "jpg", "jpeg", "webp", "gif", "bmp", "heic",
        "mp4", "mkv", "mov", "avi", "mp3", "wav", "flac",
        "pdf", "zip", "rar", "7z", "gz", "apk", "ipa", "exe"
    )

    val filePicker = rememberFilePickerLauncher(
        type = PickerType.File(extensions = null),
        mode = PickerMode.Single,
        title = stringResource(Res.string.import_pick_file_title)
    ) { file ->
        file?.let { picked ->
            coroutineScope.launch {
                val maxImportBytes = 15L * 1024L * 1024L
                try {
                    val fileName = runCatching { picked.name }.getOrDefault("export")
                    val ext = fileName.substringAfterLast('.', "").lowercase()
                    if (ext in unsupportedBinaryExtensions) {
                        onEvent(ImportEvent.OnFilePickFailed(ImportUiError.FILE_PARSE_EMPTY, fileName))
                        return@launch
                    }
                    val sizeBytes = runCatching { picked.getSize() }.getOrNull()
                    if (sizeBytes != null && sizeBytes <= 0L) {
                        onEvent(ImportEvent.OnFilePickFailed(ImportUiError.FILE_PARSE_EMPTY, fileName))
                        return@launch
                    }
                    if (sizeBytes != null && sizeBytes > maxImportBytes) {
                        onEvent(ImportEvent.OnFilePickFailed(ImportUiError.FILE_TOO_LARGE, fileName))
                        return@launch
                    }
                    val bytes = withContext(Dispatchers.Default) {
                        picked.readBytes()
                    }
                    if (bytes.isEmpty()) {
                        onEvent(ImportEvent.OnFilePickFailed(ImportUiError.FILE_PARSE_EMPTY, fileName))
                    } else if (bytes.size.toLong() > maxImportBytes) {
                        onEvent(ImportEvent.OnFilePickFailed(ImportUiError.FILE_TOO_LARGE, fileName))
                    } else {
                        onEvent(ImportEvent.OnFilePicked(fileName, bytes))
                    }
                } catch (e: Exception) {
                    onEvent(ImportEvent.OnFilePickFailed(ImportUiError.FILE_READ_FAILED, e.message))
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 20.dp)
    ) {
        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OmniBackButton(onClick = onBackClick)
            Spacer(modifier = Modifier.width(14.dp))
            Text(
                text = stringResource(state.selectedSource.titleRes()),
                color = onBgColor,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Mode switch for platforms that support both Username and Export File
            if (
                state.selectedSource == ImportSource.LETTERBOXD ||
                state.selectedSource == ImportSource.SHIKIMORI ||
                state.selectedSource == ImportSource.MYANIMELIST
            ) {
                val modePairs = if (state.selectedSource == ImportSource.LETTERBOXD) {
                    listOf(
                        ImportInputMode.FILE to stringResource(Res.string.import_mode_file),
                        ImportInputMode.USERNAME to stringResource(Res.string.import_mode_rss)
                    )
                } else {
                    listOf(
                        ImportInputMode.USERNAME to stringResource(Res.string.import_mode_username),
                        ImportInputMode.FILE to stringResource(Res.string.import_mode_file)
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDark) Color(0xFF1E1E1E) else Color(0xFFECEEF4))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    modePairs.forEach { (mode, label) ->
                        val selected = state.inputMode == mode
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) accent else Color.Transparent)
                                .clickable { onEvent(ImportEvent.OnSelectInputMode(mode)) }
                                .padding(vertical = 11.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = if (selected) Color.White else secondaryText,
                                fontSize = 13.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                textAlign = TextAlign.Center,
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            // Helpful per-source guide card
            val guideText = when {
                state.selectedSource == ImportSource.ANILIST -> stringResource(Res.string.import_anilist_guide)
                state.selectedSource == ImportSource.LETTERBOXD && state.inputMode == ImportInputMode.FILE ->
                    stringResource(Res.string.import_letterboxd_csv_guide)
                state.selectedSource == ImportSource.LETTERBOXD ->
                    stringResource(Res.string.import_letterboxd_rss_guide)
                state.selectedSource == ImportSource.SHIKIMORI && state.inputMode == ImportInputMode.USERNAME ->
                    stringResource(Res.string.import_shikimori_username_guide)
                state.selectedSource == ImportSource.SHIKIMORI ->
                    stringResource(Res.string.import_shikimori_file_guide)
                state.selectedSource == ImportSource.MYANIMELIST && state.inputMode == ImportInputMode.USERNAME ->
                    stringResource(Res.string.import_mal_username_guide)
                state.selectedSource == ImportSource.MYANIMELIST ->
                    stringResource(Res.string.import_mal_xml_guide)
                state.selectedSource == ImportSource.IMDB_FILE ->
                    stringResource(Res.string.import_imdb_file_guide)
                else -> stringResource(Res.string.import_paste_guide)
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = cardColor,
                border = BorderStroke(1.dp, borderColor)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = guideText,
                        color = secondaryText,
                        fontSize = 13.5.sp,
                        lineHeight = 20.sp
                    )

                    if (state.selectedSource == ImportSource.LETTERBOXD && state.inputMode == ImportInputMode.FILE) {
                        ImportFileTipsList(
                            tips = listOf(
                                "ratings.csv" to stringResource(Res.string.import_letterboxd_tip_ratings),
                                "watched.csv" to stringResource(Res.string.import_letterboxd_tip_watched),
                                "diary.csv" to stringResource(Res.string.import_letterboxd_tip_diary),
                                "watchlist.csv" to stringResource(Res.string.import_letterboxd_tip_watchlist),
                                "likes/films.csv" to stringResource(Res.string.import_letterboxd_tip_likes)
                            ),
                            accent = accent,
                            onBgColor = onBgColor,
                            secondaryText = secondaryText,
                            isDark = isDark
                        )
                    } else if (state.selectedSource == ImportSource.IMDB_FILE) {
                        ImportFileTipsList(
                            tips = listOf(
                                "IMDb" to stringResource(Res.string.import_imdb_tip_imdb),
                                "Trakt" to stringResource(Res.string.import_imdb_tip_trakt),
                                "Simkl" to stringResource(Res.string.import_imdb_tip_simkl)
                            ),
                            accent = accent,
                            onBgColor = onBgColor,
                            secondaryText = secondaryText,
                            isDark = isDark
                        )
                    }
                }
            }

            // Error banner if present
            if (state.error != ImportUiError.NONE) {
                val errorMsg = resolveImportErrorMessage(state.error)
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFFE53935).copy(alpha = if (isDark) 0.18f else 0.10f),
                    border = BorderStroke(1.dp, Color(0xFFE53935).copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFE53935),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = errorMsg,
                            color = if (isDark) Color(0xFFFFB4B4) else Color(0xFFB71C1C),
                            fontSize = 13.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }

            // Input area depending on mode
            when (state.inputMode) {
                ImportInputMode.USERNAME -> {
                    val placeholderText = when (state.selectedSource) {
                        ImportSource.ANILIST -> stringResource(Res.string.import_username_placeholder_anilist)
                        ImportSource.LETTERBOXD -> stringResource(Res.string.import_username_placeholder_letterboxd)
                        ImportSource.SHIKIMORI -> stringResource(Res.string.import_username_placeholder_shikimori)
                        else -> stringResource(Res.string.import_username_placeholder_mal)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = stringResource(Res.string.import_username_label),
                            color = onBgColor,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        OmniOutlinedTextField(
                            value = state.usernameInput,
                            onValueChange = { onEvent(ImportEvent.OnUsernameChanged(it)) },
                            singleLine = true,
                            placeholder = {
                                Text(
                                    text = placeholderText,
                                    color = secondaryText.copy(alpha = 0.65f),
                                    fontSize = 14.sp
                                )
                            },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            keyboardActions = KeyboardActions(
                                onDone = {
                                    focusManager.clearFocus()
                                    onEvent(ImportEvent.OnFetchByUsername)
                                }
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = fieldBg,
                                unfocusedContainerColor = fieldBg,
                                focusedBorderColor = accent,
                                unfocusedBorderColor = borderColor,
                                focusedTextColor = onBgColor,
                                unfocusedTextColor = onBgColor,
                                cursorColor = accent
                            )
                        )
                    }

                    if (state.selectedSource == ImportSource.LETTERBOXD) {
                        FiveStarsFavoriteSwitchRow(
                            checked = state.treatFiveStarsAsFavorite,
                            onCheckedChange = { onEvent(ImportEvent.OnTreatFiveStarsChanged(it)) },
                            accent = accent,
                            cardColor = cardColor,
                            borderColor = borderColor,
                            onBgColor = onBgColor,
                            secondaryText = secondaryText
                        )
                    }
                }

                ImportInputMode.FILE -> {
                    val fileHint = when (state.selectedSource) {
                        ImportSource.LETTERBOXD -> stringResource(Res.string.import_pick_file_hint_csv)
                        ImportSource.SHIKIMORI -> stringResource(Res.string.import_pick_file_hint_shikimori)
                        ImportSource.MYANIMELIST -> stringResource(Res.string.import_pick_file_hint_xml)
                        else -> stringResource(Res.string.import_pick_file_hint_any)
                    }

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { filePicker.launch() },
                        shape = RoundedCornerShape(20.dp),
                        color = accent.copy(alpha = if (isDark) 0.14f else 0.08f),
                        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(accent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    tint = accent,
                                    modifier = Modifier.size(30.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(Res.string.import_pick_file_button),
                                color = onBgColor,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = fileHint,
                                color = secondaryText,
                                fontSize = 13.sp
                            )
                        }
                    }

                    if (state.selectedSource == ImportSource.LETTERBOXD) {
                        FiveStarsFavoriteSwitchRow(
                            checked = state.treatFiveStarsAsFavorite,
                            onCheckedChange = { onEvent(ImportEvent.OnTreatFiveStarsChanged(it)) },
                            accent = accent,
                            cardColor = cardColor,
                            borderColor = borderColor,
                            onBgColor = onBgColor,
                            secondaryText = secondaryText
                        )
                    }

                    if (state.selectedSource != ImportSource.MYANIMELIST && state.selectedSource != ImportSource.SHIKIMORI) {
                        DefaultTargetListSelector(
                            selected = state.defaultListType,
                            onSelect = { onEvent(ImportEvent.OnDefaultListChanged(it)) },
                            helperText = stringResource(Res.string.import_default_list_file_helper),
                            accent = accent,
                            onBgColor = onBgColor,
                            secondaryText = secondaryText,
                            isDark = isDark
                        )
                    }
                }

                ImportInputMode.PASTE_TEXT -> {
                    DefaultCategorySelector(
                        selected = state.defaultMediaType,
                        onSelect = { onEvent(ImportEvent.OnDefaultMediaTypeChanged(it)) },
                        accent = accent,
                        onBgColor = onBgColor,
                        secondaryText = secondaryText,
                        isDark = isDark
                    )

                    DefaultTargetListSelector(
                        selected = state.defaultListType,
                        onSelect = { onEvent(ImportEvent.OnDefaultListChanged(it)) },
                        helperText = stringResource(Res.string.import_default_list_paste_helper),
                        accent = accent,
                        onBgColor = onBgColor,
                        secondaryText = secondaryText,
                        isDark = isDark
                    )

                    val detectedLines = state.pastedTextInput
                        .lineSequence()
                        .count { raw ->
                            val t = raw.trim()
                            t.isNotEmpty() && !t.startsWith("//") &&
                                (!t.startsWith("#") || Regex("""^#\d+\s+\S""").containsMatchIn(t))
                        }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OmniOutlinedTextField(
                            value = state.pastedTextInput,
                            onValueChange = { onEvent(ImportEvent.OnPastedTextChanged(it)) },
                            singleLine = false,
                            minLines = 6,
                            maxLines = 10,
                            placeholder = {
                                Text(
                                    text = stringResource(Res.string.import_paste_placeholder),
                                    color = secondaryText.copy(alpha = 0.65f),
                                    fontSize = 13.5.sp
                                )
                            },
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth(),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = fieldBg,
                                unfocusedContainerColor = fieldBg,
                                focusedBorderColor = accent,
                                unfocusedBorderColor = borderColor,
                                focusedTextColor = onBgColor,
                                unfocusedTextColor = onBgColor,
                                cursorColor = accent
                            )
                        )
                        if (detectedLines > 0) {
                            Text(
                                text = stringResource(Res.string.import_paste_lines_detected, detectedLines),
                                color = accent,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }

        // Bottom primary action for Username and Paste modes (File mode triggers immediately upon file pick)
        if (state.inputMode != ImportInputMode.FILE) {
            val isActionEnabled = when (state.inputMode) {
                ImportInputMode.USERNAME -> state.usernameInput.isNotBlank() && !state.isFetchingSource
                ImportInputMode.PASTE_TEXT -> state.pastedTextInput.isNotBlank()
                ImportInputMode.FILE -> false
            }
            Button(
                onClick = {
                    focusManager.clearFocus()
                    if (state.inputMode == ImportInputMode.USERNAME) {
                        onEvent(ImportEvent.OnFetchByUsername)
                    } else {
                        onEvent(ImportEvent.OnSubmitPastedList)
                    }
                },
                enabled = isActionEnabled,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 14.dp)
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    disabledContainerColor = accent.copy(alpha = 0.35f)
                )
            ) {
                if (state.isFetchingSource) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Text(
                        text = if (state.inputMode == ImportInputMode.USERNAME) {
                            stringResource(Res.string.import_fetch_button)
                        } else {
                            stringResource(Res.string.import_match_list_button)
                        },
                        color = Color.White,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun FiveStarsFavoriteSwitchRow(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    accent: Color,
    cardColor: Color,
    borderColor: Color,
    onBgColor: Color,
    secondaryText: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.import_five_stars_favorite_label),
                    color = onBgColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(Res.string.import_five_stars_favorite_desc),
                    color = secondaryText,
                    fontSize = 12.sp,
                    lineHeight = 16.sp
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = accent
                )
            )
        }
    }
}

@Composable
private fun ImportFileTipsList(
    tips: List<Pair<String, String>>,
    accent: Color,
    onBgColor: Color,
    secondaryText: Color,
    isDark: Boolean
) {
    val dividerColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        tips.forEachIndexed { index, (badge, description) ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = accent.copy(alpha = if (isDark) 0.18f else 0.12f)
                ) {
                    Text(
                        text = badge,
                        color = accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Text(
                    text = description,
                    color = onBgColor.copy(alpha = 0.86f),
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (index < tips.lastIndex) {
                HorizontalDivider(color = dividerColor, thickness = 1.dp)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefaultTargetListSelector(
    selected: LibraryListType,
    onSelect: (LibraryListType) -> Unit,
    helperText: String?,
    accent: Color,
    onBgColor: Color,
    secondaryText: Color,
    isDark: Boolean
) {
    val options = listOf(
        LibraryListType.WATCHED to stringResource(Res.string.library_list_watched),
        LibraryListType.PLAN_TO_WATCH to stringResource(Res.string.library_list_plan_to_watch),
        LibraryListType.FAVORITES to stringResource(Res.string.library_list_favorites),
        LibraryListType.DROPPED to stringResource(Res.string.library_list_dropped)
    )

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = stringResource(Res.string.import_default_list_label),
            color = onBgColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        if (!helperText.isNullOrBlank()) {
            Text(
                text = helperText,
                color = secondaryText,
                fontSize = 12.sp,
                lineHeight = 17.sp
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (type, label) ->
                val isSelected = selected == type
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) accent else if (isDark) Color(0xFF1E1E1E) else Color(0xFFECEEF4),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(type) }
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.White else secondaryText,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DefaultCategorySelector(
    selected: ImportMediaTypeHint,
    onSelect: (ImportMediaTypeHint) -> Unit,
    accent: Color,
    onBgColor: Color,
    secondaryText: Color,
    isDark: Boolean
) {
    val options = listOf(
        ImportMediaTypeHint.AUTO to stringResource(Res.string.import_category_auto),
        ImportMediaTypeHint.MOVIE to stringResource(Res.string.library_tab_movies),
        ImportMediaTypeHint.SERIES to stringResource(Res.string.library_tab_series),
        ImportMediaTypeHint.ANIME_SERIES to stringResource(Res.string.library_tab_anime)
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(Res.string.import_default_category_label),
            color = onBgColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { (hint, label) ->
                val isSelected = selected == hint
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) accent else if (isDark) Color(0xFF1E1E1E) else Color(0xFFECEEF4),
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(hint) }
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) Color.White else secondaryText,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun resolveImportErrorMessage(error: ImportUiError): String = when (error) {
    ImportUiError.NONE -> ""
    ImportUiError.EMPTY_INPUT -> stringResource(Res.string.import_error_empty_input)
    ImportUiError.USER_NOT_FOUND -> stringResource(Res.string.import_error_user_not_found)
    ImportUiError.EMPTY_LIST -> stringResource(Res.string.import_error_empty_list)
    ImportUiError.PRIVATE_OR_UNAVAILABLE -> stringResource(Res.string.import_error_private)
    ImportUiError.FILE_PARSE_EMPTY -> stringResource(Res.string.import_error_file_parse)
    ImportUiError.FILE_TOO_LARGE -> stringResource(Res.string.import_error_file_too_large)
    ImportUiError.FILE_READ_FAILED -> stringResource(Res.string.import_error_file_read_failed)
    ImportUiError.NO_MATCHES_FOUND -> stringResource(Res.string.import_error_no_matches)
    ImportUiError.COMMIT_FAILED -> stringResource(Res.string.import_error_commit_failed)
    ImportUiError.NETWORK_ERROR -> stringResource(Res.string.import_error_network)
}
