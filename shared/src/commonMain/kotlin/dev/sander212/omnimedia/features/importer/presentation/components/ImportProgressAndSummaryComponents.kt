package dev.sander212.omnimedia.features.importer.presentation.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitPhase
import dev.sander212.omnimedia.features.importer.presentation.ImportState
import omnimedia.shared.generated.resources.Res
import omnimedia.shared.generated.resources.import_cancel_scan
import omnimedia.shared.generated.resources.import_committing_library
import omnimedia.shared.generated.resources.import_committing_ratings
import omnimedia.shared.generated.resources.import_committing_subtitle
import omnimedia.shared.generated.resources.import_done_another_button
import omnimedia.shared.generated.resources.import_done_failed_warning
import omnimedia.shared.generated.resources.import_done_finish_button
import omnimedia.shared.generated.resources.import_done_stat_added
import omnimedia.shared.generated.resources.import_done_stat_ratings
import omnimedia.shared.generated.resources.import_done_stat_skipped
import omnimedia.shared.generated.resources.import_done_stat_updated
import omnimedia.shared.generated.resources.import_done_subtitle
import omnimedia.shared.generated.resources.import_done_title
import omnimedia.shared.generated.resources.import_resolving_counter
import omnimedia.shared.generated.resources.import_resolving_current
import omnimedia.shared.generated.resources.import_resolving_matched
import omnimedia.shared.generated.resources.import_resolving_title
import omnimedia.shared.generated.resources.import_stop_and_preview
import org.jetbrains.compose.resources.stringResource

@Composable
fun ImportProgressContent(
    isCommitting: Boolean,
    state: ImportState,
    onStopResolving: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
    val cardColor = if (isDark) Color(0xFF1E1E1E) else Color.White
    val onBgColor = if (isDark) Color.White else Color(0xFF111318)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666A73)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val accent = state.selectedSource.accentColor()

    val processed = if (isCommitting) state.commitCompleted else state.resolveProcessed
    val total = maxOf(1, if (isCommitting) state.commitTotal else state.resolveTotal)
    val rawProgress = (processed.toFloat() / total.toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "importSmoothProgress"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = cardColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier.size(72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.fillMaxSize(),
                        color = accent,
                        trackColor = accent.copy(alpha = 0.16f),
                        strokeWidth = 4.dp
                    )
                    Icon(
                        imageVector = Icons.Rounded.Sync,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(30.dp)
                    )
                }

                Spacer(modifier = Modifier.height(22.dp))

                val heading = if (isCommitting) {
                    when (state.commitPhase) {
                        ImportCommitPhase.SAVING_LIBRARY -> stringResource(Res.string.import_committing_library)
                        ImportCommitPhase.SAVING_RATINGS -> stringResource(Res.string.import_committing_ratings)
                    }
                } else {
                    stringResource(Res.string.import_resolving_title)
                }

                Text(
                    text = heading,
                    color = onBgColor,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = if (isCommitting) {
                        stringResource(Res.string.import_committing_subtitle, processed, total)
                    } else {
                        stringResource(Res.string.import_resolving_counter, processed, total)
                    },
                    color = secondaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Continuous, smooth progress bar without Material3 track gaps or stop dots.
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(accent.copy(alpha = if (isDark) 0.18f else 0.14f))
                ) {
                    if (animatedProgress > 0f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(accent.copy(alpha = 0.85f), accent)
                                    )
                                )
                        )
                    }
                }

                if (!isCommitting) {
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(Res.string.import_resolving_matched, state.resolveMatchedSoFar),
                        color = accent,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )

                    if (state.resolveCurrentTitle.isNotBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(Res.string.import_resolving_current, state.resolveCurrentTitle),
                            color = secondaryText,
                            fontSize = 12.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    OutlinedButton(
                        onClick = onStopResolving,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (state.resolveMatchedSoFar > 0) {
                                stringResource(Res.string.import_stop_and_preview, state.resolveMatchedSoFar)
                            } else {
                                stringResource(Res.string.import_cancel_scan)
                            },
                            color = onBgColor,
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ImportDoneContent(
    state: ImportState,
    onImportAnother: () -> Unit,
    onFinish: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val bgColor = if (isDark) Color(0xFF121212) else Color(0xFFFAFAFA)
    val cardColor = if (isDark) Color(0xFF1E1E1E) else Color.White
    val onBgColor = if (isDark) Color.White else Color(0xFF111318)
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666A73)
    val borderColor = if (isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val summary = state.summary

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF43A047).copy(alpha = if (isDark) 0.2f else 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color(0xFF43A047),
                    modifier = Modifier.size(48.dp)
                )
            }

            Spacer(modifier = Modifier.height(20.dp))

            Text(
                text = stringResource(Res.string.import_done_title),
                color = onBgColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(Res.string.import_done_subtitle),
                color = secondaryText,
                fontSize = 14.sp,
                textAlign = TextAlign.Center,
                lineHeight = 20.sp
            )

            if (summary != null) {
                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatTile(
                        value = summary.addedToLibrary.toString(),
                        label = stringResource(Res.string.import_done_stat_added),
                        valueColor = Color(0xFF43A047),
                        cardColor = cardColor,
                        borderColor = borderColor,
                        secondaryText = secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatTile(
                        value = summary.updatedInLibrary.toString(),
                        label = stringResource(Res.string.import_done_stat_updated),
                        valueColor = ImportBrandBlue,
                        cardColor = cardColor,
                        borderColor = borderColor,
                        secondaryText = secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SummaryStatTile(
                        value = summary.ratingsSaved.toString(),
                        label = stringResource(Res.string.import_done_stat_ratings),
                        valueColor = Color(0xFFFFB300),
                        cardColor = cardColor,
                        borderColor = borderColor,
                        secondaryText = secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                    SummaryStatTile(
                        value = summary.skippedExisting.toString(),
                        label = stringResource(Res.string.import_done_stat_skipped),
                        valueColor = secondaryText,
                        cardColor = cardColor,
                        borderColor = borderColor,
                        secondaryText = secondaryText,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (summary.failedCount > 0) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val warnAccent = if (isDark) Color(0xFFFBBF24) else Color(0xFFB45309)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = warnAccent.copy(alpha = if (isDark) 0.14f else 0.10f),
                        border = BorderStroke(1.dp, warnAccent.copy(alpha = 0.4f))
                    ) {
                        Text(
                            text = stringResource(Res.string.import_done_failed_warning, summary.failedCount),
                            color = onBgColor,
                            fontSize = 12.5.sp,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(28.dp))

            Button(
                onClick = onFinish,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = ImportBrandBlue)
            ) {
                Text(
                    text = stringResource(Res.string.import_done_finish_button),
                    color = Color.White,
                    fontSize = 15.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = onImportAnother,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, borderColor)
            ) {
                Text(
                    text = stringResource(Res.string.import_done_another_button),
                    color = onBgColor,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SummaryStatTile(
    value: String,
    label: String,
    valueColor: Color,
    cardColor: Color,
    borderColor: Color,
    secondaryText: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = cardColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 16.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                color = valueColor,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                color = secondaryText,
                fontSize = 12.sp,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
