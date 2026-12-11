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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sander212.omnimedia.core.ui.components.OmniBackButton
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.import_source_anilist_badge
import omnimedia.shared.generated.resources.import_source_anilist_desc
import omnimedia.shared.generated.resources.import_source_anilist_title
import omnimedia.shared.generated.resources.import_source_imdb_badge
import omnimedia.shared.generated.resources.import_source_imdb_desc
import omnimedia.shared.generated.resources.import_source_imdb_title
import omnimedia.shared.generated.resources.import_source_letterboxd_badge
import omnimedia.shared.generated.resources.import_source_letterboxd_desc
import omnimedia.shared.generated.resources.import_source_letterboxd_title
import omnimedia.shared.generated.resources.import_source_mal_badge
import omnimedia.shared.generated.resources.import_source_mal_desc
import omnimedia.shared.generated.resources.import_source_mal_title
import omnimedia.shared.generated.resources.import_source_paste_badge
import omnimedia.shared.generated.resources.import_source_paste_desc
import omnimedia.shared.generated.resources.import_source_paste_title
import omnimedia.shared.generated.resources.import_source_shikimori_badge
import omnimedia.shared.generated.resources.import_source_shikimori_desc
import omnimedia.shared.generated.resources.import_source_shikimori_title
import omnimedia.shared.generated.resources.import_subtitle
import omnimedia.shared.generated.resources.import_tip_banner
import omnimedia.shared.generated.resources.import_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

internal val ImportBrandBlue = Color(0xFF4C68A6)
// High-contrast (>= 4.65:1 WCAG AA) brand accents for light backgrounds & white-text buttons
internal val AniListAccent = Color(0xFF0277BD)
internal val LetterboxdAccent = Color(0xFF00843D)
internal val ShikimoriAccent = Color(0xFFD63250)
internal val MalAccent = Color(0xFF2E51A2)
internal val ImdbAccent = Color(0xFF9F6B00)
internal val PasteAccent = Color(0xFF6D47B5)

private fun ImportSource.cardAccentColor(isDark: Boolean): Color = if (isDark) {
    when (this) {
        ImportSource.ANILIST -> Color(0xFF38BDF8)
        ImportSource.LETTERBOXD -> Color(0xFF34D399)
        ImportSource.SHIKIMORI -> Color(0xFFF45B75)
        ImportSource.MYANIMELIST -> Color(0xFF6B93F0)
        ImportSource.IMDB_FILE -> Color(0xFFF5C518)
        ImportSource.PASTE_LIST -> Color(0xFFA78BFA)
    }
} else {
    accentColor()
}

internal fun ImportSource.accentColor(): Color = when (this) {
    ImportSource.ANILIST -> AniListAccent
    ImportSource.LETTERBOXD -> LetterboxdAccent
    ImportSource.SHIKIMORI -> ShikimoriAccent
    ImportSource.MYANIMELIST -> MalAccent
    ImportSource.IMDB_FILE -> ImdbAccent
    ImportSource.PASTE_LIST -> PasteAccent
}

internal fun ImportSource.titleRes(): StringResource = when (this) {
    ImportSource.ANILIST -> Res.string.import_source_anilist_title
    ImportSource.LETTERBOXD -> Res.string.import_source_letterboxd_title
    ImportSource.SHIKIMORI -> Res.string.import_source_shikimori_title
    ImportSource.MYANIMELIST -> Res.string.import_source_mal_title
    ImportSource.IMDB_FILE -> Res.string.import_source_imdb_title
    ImportSource.PASTE_LIST -> Res.string.import_source_paste_title
}

private data class ImportSourceCardSpec(
    val source: ImportSource,
    val titleRes: StringResource,
    val descRes: StringResource,
    val badgeRes: StringResource,
    val icon: ImageVector,
    val accent: Color
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ImportSourceSelectContent(
    onSelectSource: (ImportSource) -> Unit,
    onBackClick: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
    val cardColor = if (isDark) Color(0xFF1E1E1E) else Color.White
    val onBgColor = if (isDark) Color.White else Color(0xFF111318)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666A73)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)

    val sources = listOf(
        ImportSourceCardSpec(
            source = ImportSource.ANILIST,
            titleRes = Res.string.import_source_anilist_title,
            descRes = Res.string.import_source_anilist_desc,
            badgeRes = Res.string.import_source_anilist_badge,
            icon = Icons.Rounded.AutoAwesome,
            accent = ImportSource.ANILIST.cardAccentColor(isDark)
        ),
        ImportSourceCardSpec(
            source = ImportSource.LETTERBOXD,
            titleRes = Res.string.import_source_letterboxd_title,
            descRes = Res.string.import_source_letterboxd_desc,
            badgeRes = Res.string.import_source_letterboxd_badge,
            icon = Icons.Rounded.Movie,
            accent = ImportSource.LETTERBOXD.cardAccentColor(isDark)
        ),
        ImportSourceCardSpec(
            source = ImportSource.SHIKIMORI,
            titleRes = Res.string.import_source_shikimori_title,
            descRes = Res.string.import_source_shikimori_desc,
            badgeRes = Res.string.import_source_shikimori_badge,
            icon = Icons.Rounded.LiveTv,
            accent = ImportSource.SHIKIMORI.cardAccentColor(isDark)
        ),
        ImportSourceCardSpec(
            source = ImportSource.MYANIMELIST,
            titleRes = Res.string.import_source_mal_title,
            descRes = Res.string.import_source_mal_desc,
            badgeRes = Res.string.import_source_mal_badge,
            icon = Icons.Rounded.Tv,
            accent = ImportSource.MYANIMELIST.cardAccentColor(isDark)
        ),
        ImportSourceCardSpec(
            source = ImportSource.IMDB_FILE,
            titleRes = Res.string.import_source_imdb_title,
            descRes = Res.string.import_source_imdb_desc,
            badgeRes = Res.string.import_source_imdb_badge,
            icon = Icons.Rounded.TableChart,
            accent = ImportSource.IMDB_FILE.cardAccentColor(isDark)
        ),
        ImportSourceCardSpec(
            source = ImportSource.PASTE_LIST,
            titleRes = Res.string.import_source_paste_title,
            descRes = Res.string.import_source_paste_desc,
            badgeRes = Res.string.import_source_paste_badge,
            icon = Icons.Rounded.ContentPaste,
            accent = ImportSource.PASTE_LIST.cardAccentColor(isDark)
        )
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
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
                text = stringResource(Res.string.import_title),
                color = onBgColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(Res.string.import_subtitle),
            color = secondaryText,
            fontSize = 14.sp,
            lineHeight = 20.sp
        )

        Spacer(modifier = Modifier.height(18.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 28.dp)
        ) {
            items(sources, key = { it.source.name }) { spec ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { onSelectSource(spec.source) },
                    shape = RoundedCornerShape(20.dp),
                    color = cardColor,
                    border = BorderStroke(1.dp, borderColor),
                    shadowElevation = if (isDark) 0.dp else 1.5.dp
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(15.dp))
                                .background(spec.accent.copy(alpha = if (isDark) 0.18f else 0.12f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = spec.icon,
                                contentDescription = null,
                                tint = spec.accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = stringResource(spec.titleRes),
                                    color = onBgColor,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = spec.accent.copy(alpha = if (isDark) 0.18f else 0.12f)
                                ) {
                                    Text(
                                        text = stringResource(spec.badgeRes),
                                        color = spec.accent,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(spec.descRes),
                                color = secondaryText,
                                fontSize = 13.sp,
                                lineHeight = 18.sp
                            )
                        }

                        Spacer(modifier = Modifier.width(6.dp))

                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = null,
                            tint = secondaryText,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            item {
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    color = ImportBrandBlue.copy(alpha = if (isDark) 0.14f else 0.08f),
                    border = BorderStroke(1.dp, ImportBrandBlue.copy(alpha = 0.2f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = ImportBrandBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = stringResource(Res.string.import_tip_banner),
                            color = onBgColor.copy(alpha = 0.85f),
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp
                        )
                    }
                }
            }
        }
    }
}
