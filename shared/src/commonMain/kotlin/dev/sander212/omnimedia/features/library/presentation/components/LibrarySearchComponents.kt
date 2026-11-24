package dev.sander212.omnimedia.features.library.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import dev.sander212.omnimedia.core.ui.components.OmniBasicTextField
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.library.presentation.LibrarySearchResultItem
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.library_list_dropped
import omnimedia.shared.generated.resources.library_list_favorites
import omnimedia.shared.generated.resources.library_list_plan_to_watch
import omnimedia.shared.generated.resources.library_list_watched
import omnimedia.shared.generated.resources.library_search_clear
import omnimedia.shared.generated.resources.library_search_no_results
import org.jetbrains.compose.resources.stringResource

fun matchesLibraryQuery(title: String, rawQuery: String): Boolean {
    val trimmed = rawQuery.trim()
    if (trimmed.isEmpty()) return true
    if (title.contains(trimmed, ignoreCase = true)) return true

    val normalizedTitle = normalizeForLibrarySearch(title)
    val queryTokens = normalizeForLibrarySearch(trimmed)
        .split(' ')
        .filter { it.isNotEmpty() }
    if (queryTokens.isEmpty()) return true
    return queryTokens.all { token -> normalizedTitle.contains(token) }
}

private fun normalizeForLibrarySearch(text: String): String {
    val sb = StringBuilder(text.length)
    var lastWasSpace = true
    for (ch in text.lowercase()) {
        if (ch.isLetterOrDigit()) {
            sb.append(ch)
            lastWasSpace = false
        } else if (!lastWasSpace) {
            sb.append(' ')
            lastWasSpace = true
        }
    }
    return sb.toString().trim()
}

@Composable
fun LibrarySearchBar(
    query: String,
    placeholder: String,
    onQueryChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val barBg = if (isDark) Color(0xFF232323) else Color(0xFFEEEEEE)
    val textColor = MaterialTheme.colorScheme.onBackground
    val hintColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)

    val keyboardController = LocalSoftwareKeyboardController.current
    val focusManager = LocalFocusManager.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(50.dp)
            .background(barBg, RoundedCornerShape(25.dp))
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.Search,
            contentDescription = null,
            tint = hintColor,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Box(modifier = Modifier.weight(1f)) {
            if (query.isEmpty()) {
                Text(
                    text = placeholder,
                    color = hintColor,
                    fontSize = 15.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OmniBasicTextField(
                value = query,
                onValueChange = onQueryChange,
                textStyle = TextStyle(color = textColor, fontSize = 15.sp),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(
                    onSearch = {
                        keyboardController?.hide()
                        focusManager.clearFocus()
                    }
                )
            )
        }
        AnimatedVisibility(
            visible = query.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(if (isDark) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.08f))
                    .clickable { onQueryChange("") },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(Res.string.library_search_clear),
                    tint = textColor.copy(alpha = 0.75f),
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@Composable
fun LibrarySearchEmptyState(
    query: String,
    onClearClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = isSystemInDarkTheme()
    val onBgColor = MaterialTheme.colorScheme.onBackground
    val secondaryText = if (isDark) Color(0xFF9E9EA8) else Color(0xFF666A73)
    val accent = Color(0xFF5A75B3)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(if (isDark) Color(0xFF1F1F24) else Color(0xFFECEEF4)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SearchOff,
                contentDescription = null,
                tint = secondaryText,
                modifier = Modifier.size(30.dp)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        Text(
            text = stringResource(Res.string.library_search_no_results, query.trim()),
            color = onBgColor.copy(alpha = 0.85f),
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(14.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = accent.copy(alpha = if (isDark) 0.18f else 0.12f),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable(onClick = onClearClick)
        ) {
            Text(
                text = stringResource(Res.string.library_search_clear),
                color = if (isDark) Color(0xFF9FB4E8) else accent,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
            )
        }
    }
}

@Composable
fun LibraryGlobalSearchResultsList(
    results: List<LibrarySearchResultItem>,
    query: String,
    isDark: Boolean,
    onClearQuery: () -> Unit,
    onItemClick: (MediaPreview) -> Unit,
    modifier: Modifier = Modifier
) {
    if (results.isEmpty()) {
        LibrarySearchEmptyState(
            query = query,
            onClearClick = onClearQuery,
            modifier = modifier
        )
        return
    }

    val cardBg = if (isDark) Color(0xFF1E1E1E) else Color.White
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val onBgColor = if (isDark) Color.White else Color(0xFF111318)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666A73)

    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        items(results, key = { "${it.preview.mediaType.name}_${it.preview.id}_${it.listType.name}" }) { entry ->
            val listColor = when (entry.listType) {
                LibraryListType.FAVORITES -> Color(0xFF5C6BC0)
                LibraryListType.WATCHED -> Color(0xFF43A047)
                LibraryListType.PLAN_TO_WATCH -> if (isDark) Color(0xFFB0BEC5) else Color(0xFF455A64)
                LibraryListType.DROPPED -> Color(0xFFE53935)
            }
            val listLabel = when (entry.listType) {
                LibraryListType.FAVORITES -> stringResource(Res.string.library_list_favorites)
                LibraryListType.WATCHED -> stringResource(Res.string.library_list_watched)
                LibraryListType.PLAN_TO_WATCH -> stringResource(Res.string.library_list_plan_to_watch)
                LibraryListType.DROPPED -> stringResource(Res.string.library_list_dropped)
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onItemClick(entry.preview) },
                shape = RoundedCornerShape(16.dp),
                color = cardBg,
                border = BorderStroke(1.dp, borderColor),
                shadowElevation = if (isDark) 0.dp else 1.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = entry.preview.posterUrl,
                        contentDescription = entry.preview.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(width = 48.dp, height = 70.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isDark) Color(0xFF2B2B2B) else Color(0xFFE9ECF2))
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = entry.preview.title,
                            color = onBgColor,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = listColor.copy(alpha = if (isDark) 0.22f else 0.12f)
                            ) {
                                Text(
                                    text = listLabel,
                                    color = listColor,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                            val ratingDouble = entry.preview.rating.toDoubleOrNull() ?: 0.0
                            if (ratingDouble > 0.0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Star,
                                        contentDescription = null,
                                        tint = Color(0xFFFFB300),
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = entry.preview.rating,
                                        color = secondaryText,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
