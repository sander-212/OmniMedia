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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.features.importer.domain.model.ResolvedImportItem
import dev.sander212.omnimedia.features.importer.presentation.ImportEvent
import dev.sander212.omnimedia.features.importer.presentation.ImportPreviewTab
import dev.sander212.omnimedia.features.importer.presentation.ImportState
import dev.sander212.omnimedia.features.importer.presentation.ImportUiError
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.import_preview_confirm_button
import omnimedia.shared.generated.resources.import_preview_deselect_all
import omnimedia.shared.generated.resources.import_preview_empty_unmatched
import omnimedia.shared.generated.resources.import_preview_in_library
import omnimedia.shared.generated.resources.import_preview_overwrite_desc
import omnimedia.shared.generated.resources.import_preview_overwrite_title
import omnimedia.shared.generated.resources.import_preview_ratings_desc
import omnimedia.shared.generated.resources.import_preview_ratings_title
import omnimedia.shared.generated.resources.import_preview_select_all
import omnimedia.shared.generated.resources.import_preview_tab_matched
import omnimedia.shared.generated.resources.import_preview_tab_unmatched
import omnimedia.shared.generated.resources.import_preview_tap_list_hint
import omnimedia.shared.generated.resources.import_preview_title
import omnimedia.shared.generated.resources.library_list_dropped
import omnimedia.shared.generated.resources.library_list_favorites
import omnimedia.shared.generated.resources.library_list_plan_to_watch
import omnimedia.shared.generated.resources.library_list_watched
import omnimedia.shared.generated.resources.library_tab_anime
import omnimedia.shared.generated.resources.library_tab_movies
import omnimedia.shared.generated.resources.library_tab_series
import org.jetbrains.compose.resources.stringResource

@Composable
fun ImportPreviewContent(
    state: ImportState,
    onEvent: (ImportEvent) -> Unit,
    onBackClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
    val cardColor = if (isDark) Color(0xFF1E1E1E) else Color.White
    val onBgColor = if (isDark) Color.White else Color(0xFF111318)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666A73)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val accent = state.selectedSource.accentColor()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OmniBackButton(onClick = onBackClick)
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(Res.string.import_preview_title),
                    color = onBgColor,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                val resolvedSourceLabel = state.sourceLabel.ifBlank {
                    stringResource(state.selectedSource.titleRes())
                }
                if (resolvedSourceLabel.isNotBlank()) {
                    Text(
                        text = resolvedSourceLabel,
                        color = secondaryText,
                        fontSize = 12.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // Matched / Unmatched tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(if (isDark) Color(0xFF1E1E1E) else Color(0xFFECEEF4))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            PreviewTabPill(
                label = stringResource(Res.string.import_preview_tab_matched, state.resolvedItems.size),
                selected = state.previewTab == ImportPreviewTab.MATCHED,
                accent = accent,
                secondaryText = secondaryText,
                modifier = Modifier.weight(1f),
                onClick = { onEvent(ImportEvent.OnPreviewTabSelected(ImportPreviewTab.MATCHED)) }
            )
            PreviewTabPill(
                label = stringResource(Res.string.import_preview_tab_unmatched, state.unmatchedItems.size),
                selected = state.previewTab == ImportPreviewTab.UNMATCHED,
                accent = accent,
                secondaryText = secondaryText,
                modifier = Modifier.weight(1f),
                onClick = { onEvent(ImportEvent.OnPreviewTabSelected(ImportPreviewTab.UNMATCHED)) }
            )
        }

        if (state.error != ImportUiError.NONE) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                shape = RoundedCornerShape(12.dp),
                color = Color(0xFFE53935).copy(alpha = if (isDark) 0.18f else 0.10f)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = Color(0xFFE53935),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = resolveImportErrorMessage(state.error),
                        color = if (isDark) Color(0xFFFFB4B4) else Color(0xFFB71C1C),
                        fontSize = 12.5.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (state.previewTab == ImportPreviewTab.MATCHED) {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Options card (only if existing items or ratings are present)
                if (state.existingInLibraryCount > 0 || state.totalRatedCount > 0) {
                    item(key = "options_card") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = cardColor,
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                                if (state.existingInLibraryCount > 0) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(
                                                    Res.string.import_preview_overwrite_title,
                                                    state.existingInLibraryCount
                                                ),
                                                color = onBgColor,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = stringResource(Res.string.import_preview_overwrite_desc),
                                                color = secondaryText,
                                                fontSize = 11.5.sp,
                                                lineHeight = 15.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Switch(
                                            checked = state.overwriteExisting,
                                            onCheckedChange = { onEvent(ImportEvent.OnOverwriteExistingChanged(it)) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = accent
                                            )
                                        )
                                    }
                                }

                                if (state.existingInLibraryCount > 0 && state.totalRatedCount > 0) {
                                    HorizontalDivider(color = borderColor)
                                }

                                if (state.totalRatedCount > 0) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = stringResource(
                                                    Res.string.import_preview_ratings_title,
                                                    state.ratedSelectedCount
                                                ),
                                                color = onBgColor,
                                                fontSize = 13.5.sp,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = stringResource(Res.string.import_preview_ratings_desc),
                                                color = secondaryText,
                                                fontSize = 11.5.sp,
                                                lineHeight = 15.sp
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Switch(
                                            checked = state.importRatings,
                                            onCheckedChange = { onEvent(ImportEvent.OnImportRatingsChanged(it)) },
                                            colors = SwitchDefaults.colors(
                                                checkedThumbColor = Color.White,
                                                checkedTrackColor = accent
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick actions row
                item(key = "bulk_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(Res.string.import_preview_tap_list_hint),
                            color = secondaryText,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Row {
                            TextButton(
                                onClick = { onEvent(ImportEvent.OnSelectAllNew) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.import_preview_select_all),
                                    color = accent,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            TextButton(
                                onClick = { onEvent(ImportEvent.OnDeselectAll) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = stringResource(Res.string.import_preview_deselect_all),
                                    color = secondaryText,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                items(state.resolvedItems, key = { it.id }) { item ->
                    ResolvedImportRow(
                        item = item,
                        isEffectivelySelected = item.isSelected && (!item.alreadyInLibrary || state.overwriteExisting),
                        accent = accent,
                        cardColor = cardColor,
                        borderColor = borderColor,
                        onBgColor = onBgColor,
                        secondaryText = secondaryText,
                        isDark = isDark,
                        onToggleSelect = { onEvent(ImportEvent.OnToggleItemSelection(item.id)) },
                        onCycleList = { onEvent(ImportEvent.OnCycleItemTargetList(item.id)) }
                    )
                }
            }
        } else {
            if (state.unmatchedItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(Res.string.import_preview_empty_unmatched),
                        color = secondaryText,
                        fontSize = 14.sp
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.unmatchedItems, key = { it.entry.sourceKey }) { unmatched ->
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = cardColor,
                            border = BorderStroke(1.dp, borderColor)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = unmatched.entry.title,
                                        color = onBgColor,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    unmatched.entry.year?.let { year ->
                                        Text(
                                            text = year.toString(),
                                            color = secondaryText,
                                            fontSize = 12.sp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky bottom CTA bar
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = cardColor,
            shadowElevation = 8.dp
        ) {
            Button(
                onClick = { onEvent(ImportEvent.OnConfirmImport) },
                enabled = state.selectedCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ImportBrandBlue,
                    disabledContainerColor = ImportBrandBlue.copy(alpha = 0.35f)
                )
            ) {
                Text(
                    text = stringResource(Res.string.import_preview_confirm_button, state.selectedCount),
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun PreviewTabPill(
    label: String,
    selected: Boolean,
    accent: Color,
    secondaryText: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = if (selected) Color.White else secondaryText,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ResolvedImportRow(
    item: ResolvedImportItem,
    isEffectivelySelected: Boolean,
    accent: Color,
    cardColor: Color,
    borderColor: Color,
    onBgColor: Color,
    secondaryText: Color,
    isDark: Boolean,
    onToggleSelect: () -> Unit,
    onCycleList: () -> Unit
) {
    val listColor = when (item.targetList) {
        LibraryListType.FAVORITES -> Color(0xFF5C6BC0)
        LibraryListType.WATCHED -> Color(0xFF43A047)
        LibraryListType.PLAN_TO_WATCH -> if (isDark) Color(0xFFB0BEC5) else Color(0xFF455A64)
        LibraryListType.DROPPED -> Color(0xFFE53935)
    }
    val listLabel = when (item.targetList) {
        LibraryListType.FAVORITES -> stringResource(Res.string.library_list_favorites)
        LibraryListType.WATCHED -> stringResource(Res.string.library_list_watched)
        LibraryListType.PLAN_TO_WATCH -> stringResource(Res.string.library_list_plan_to_watch)
        LibraryListType.DROPPED -> stringResource(Res.string.library_list_dropped)
    }
    val categoryLabel = when (item.media.mediaType) {
        MediaType.MOVIE -> stringResource(Res.string.library_tab_movies)
        MediaType.SERIAL -> stringResource(Res.string.library_tab_series)
        MediaType.ANIME -> stringResource(Res.string.library_tab_anime)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (isEffectivelySelected) 1f else 0.58f)
            .clip(RoundedCornerShape(16.dp))
            .clickable { onToggleSelect() },
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = BorderStroke(
            width = if (isEffectivelySelected) 1.2.dp else 1.dp,
            color = if (isEffectivelySelected) accent.copy(alpha = 0.45f) else borderColor
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = item.media.posterUrl,
                contentDescription = item.media.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(width = 48.dp, height = 70.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isDark) Color(0xFF2B2B2B) else Color(0xFFE9ECF2))
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.media.title,
                    color = onBgColor,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    val metaText = buildString {
                        append(categoryLabel)
                        if (item.releaseYear.isNotBlank()) {
                            append(" • ")
                            append(item.releaseYear)
                        }
                    }
                    Text(
                        text = metaText,
                        color = secondaryText,
                        fontSize = 12.sp
                    )
                    if (item.alreadyInLibrary) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = ImportBrandBlue.copy(alpha = if (isDark) 0.22f else 0.12f)
                        ) {
                            Text(
                                text = stringResource(Res.string.import_preview_in_library),
                                color = ImportBrandBlue,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = listColor.copy(alpha = if (isDark) 0.22f else 0.12f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onCycleList() }
                    ) {
                        Text(
                            text = listLabel,
                            color = listColor,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }

                    item.userRating?.let { rating ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = Color(0xFFFFB300),
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "$rating/10",
                                color = onBgColor.copy(alpha = 0.85f),
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(8.dp))

            Icon(
                imageVector = if (isEffectivelySelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (isEffectivelySelected) accent else secondaryText.copy(alpha = 0.6f),
                modifier = Modifier.size(24.dp)
            )
        }
    }
}
