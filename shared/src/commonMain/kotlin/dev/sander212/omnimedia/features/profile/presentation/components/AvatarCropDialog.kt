package dev.sander212.omnimedia.features.profile.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import dev.sander212.omnimedia.core.utils.AvatarCropMath
import dev.sander212.omnimedia.core.utils.AvatarCropParams
import dev.sander212.omnimedia.core.utils.DecodedAvatarPreview
import omnimedia.shared.generated.resources.*
import org.jetbrains.compose.resources.stringResource
import kotlin.math.min
import kotlin.math.roundToInt

@Composable
fun AvatarCropDialog(
    preview: DecodedAvatarPreview,
    initialParams: AvatarCropParams,
    isApplying: Boolean,
    onPickAnotherPhoto: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (AvatarCropParams) -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val primaryBlue = Color(0xFF5A75B3)
    val dialogBg = if (isDark) Color(0xFF1A1A1E) else Color(0xFFFFFFFF)
    val textColor = if (isDark) Color.White else Color.Black
    val secondaryText = if (isDark) Color(0xFFAAAAAA) else Color(0xFF666666)
    val borderColor = if (isDark) Color(0xFF33333A) else Color(0xFFE0E0E5)

    var cropParams by remember(preview, initialParams) {
        mutableStateOf(
            AvatarCropMath.clamp(
                params = initialParams,
                imageWidth = preview.width,
                imageHeight = preview.height
            )
        )
    }

    val isAlreadyCentered = cropParams == AvatarCropParams.CENTERED

    Dialog(
        onDismissRequest = {
            if (!isApplying) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !isApplying,
            dismissOnClickOutside = !isApplying
        )
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 460.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = dialogBg)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp)
            ) {
                Text(
                    text = stringResource(Res.string.profile_crop_avatar_title),
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 20.sp,
                    color = textColor
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(Res.string.profile_crop_avatar_hint),
                    fontSize = 13.sp,
                    color = secondaryText,
                    lineHeight = 18.sp
                )

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive 1:1 circular crop stage
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 320.dp)
                        .align(Alignment.CenterHorizontally)
                        .aspectRatio(1f)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFF101012))
                ) {
                    val viewportDp = maxWidth
                    val viewportPx = with(LocalDensity.current) { viewportDp.toPx() }
                    val minSide = min(preview.width, preview.height).coerceAtLeast(1).toFloat()
                    val baseWidthDp = viewportDp * (preview.width.toFloat() / minSide)
                    val baseHeightDp = viewportDp * (preview.height.toFloat() / minSide)

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds()
                            .pointerInput(preview.width, preview.height, viewportPx, isApplying) {
                                if (isApplying) return@pointerInput
                                detectTransformGestures { centroid, pan, zoom, _ ->
                                    cropParams = AvatarCropMath.applyTransformGesture(
                                        current = cropParams,
                                        imageWidth = preview.width,
                                        imageHeight = preview.height,
                                        viewportSizePx = viewportPx,
                                        centroidX = centroid.x,
                                        centroidY = centroid.y,
                                        panX = pan.x,
                                        panY = pan.y,
                                        zoomChange = zoom
                                    )
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = preview.bitmap,
                            contentDescription = stringResource(Res.string.profile_avatar_preview_cd),
                            contentScale = ContentScale.FillBounds,
                            modifier = Modifier
                                .requiredSize(width = baseWidthDp, height = baseHeightDp)
                                .graphicsLayer {
                                    scaleX = cropParams.scale
                                    scaleY = cropParams.scale
                                    translationX = cropParams.normalizedOffsetX * viewportPx
                                    translationY = cropParams.normalizedOffsetY * viewportPx
                                }
                        )

                        // Circular cutout mask + alignment guides
                        Canvas(
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                        ) {
                            val radius = size.minDimension / 2f
                            val center = Offset(size.width / 2f, size.height / 2f)

                            // Dark scrim outside the avatar circle
                            drawRect(color = Color.Black.copy(alpha = 0.62f))
                            drawCircle(
                                color = Color.Transparent,
                                radius = radius,
                                center = center,
                                blendMode = BlendMode.Clear
                            )

                            // Subtle center crosshair to make centering effortless
                            val crossLen = radius * 0.14f
                            val guideColor = Color.White.copy(alpha = 0.32f)
                            val strokePx = 1.dp.toPx()
                            drawLine(
                                color = guideColor,
                                start = Offset(center.x - crossLen, center.y),
                                end = Offset(center.x + crossLen, center.y),
                                strokeWidth = strokePx
                            )
                            drawLine(
                                color = guideColor,
                                start = Offset(center.x, center.y - crossLen),
                                end = Offset(center.x, center.y + crossLen),
                                strokeWidth = strokePx
                            )

                            // Crisp circular crop border
                            drawCircle(
                                color = Color.White.copy(alpha = 0.9f),
                                radius = radius - 1.dp.toPx(),
                                center = center,
                                style = Stroke(width = 2.dp.toPx())
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Precision zoom slider for one-handed adjustments
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ZoomOut,
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Slider(
                        value = cropParams.scale,
                        onValueChange = { newScale ->
                            cropParams = AvatarCropMath.clamp(
                                params = cropParams.copy(scale = newScale),
                                imageWidth = preview.width,
                                imageHeight = preview.height
                            )
                        },
                        enabled = !isApplying,
                        valueRange = AvatarCropParams.MIN_SCALE..AvatarCropParams.MAX_SCALE,
                        colors = SliderDefaults.colors(
                            thumbColor = primaryBlue,
                            activeTrackColor = primaryBlue,
                            inactiveTrackColor = primaryBlue.copy(alpha = 0.22f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 8.dp)
                    )
                    Icon(
                        imageVector = Icons.Outlined.ZoomIn,
                        contentDescription = null,
                        tint = secondaryText,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    val tenths = (cropParams.scale * 10f).roundToInt()
                    Text(
                        text = "${tenths / 10}.${tenths % 10}×",
                        color = secondaryText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(34.dp)
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Quick actions: Center & Choose another photo
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { cropParams = AvatarCropParams.CENTERED },
                        enabled = !isApplying && !isAlreadyCentered,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CenterFocusStrong,
                            contentDescription = null,
                            tint = if (!isAlreadyCentered) primaryBlue else secondaryText.copy(alpha = 0.5f),
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(Res.string.profile_crop_center_button),
                            color = if (!isAlreadyCentered) textColor else secondaryText.copy(alpha = 0.5f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onPickAnotherPhoto,
                        enabled = !isApplying,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, borderColor),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.PhotoLibrary,
                            contentDescription = null,
                            tint = primaryBlue,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(Res.string.profile_crop_other_photo_button),
                            color = textColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isApplying,
                        colors = ButtonDefaults.textButtonColors(contentColor = secondaryText),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = stringResource(Res.string.profile_cancel_button),
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp
                        )
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    Button(
                        onClick = { onConfirm(cropParams) },
                        enabled = !isApplying,
                        colors = ButtonDefaults.buttonColors(containerColor = primaryBlue),
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp)
                    ) {
                        if (isApplying) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(Res.string.profile_crop_apply_button),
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
