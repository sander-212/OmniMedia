package dev.sander212.omnimedia.core.utils

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap

@Immutable
data class DecodedAvatarPreview(
    val bitmap: ImageBitmap,
    val width: Int,
    val height: Int
)

/**
 * Decodes [sourceBytes] with proper EXIF orientation and safe downsampling for interactive
 * avatar cropping preview. Returns null if the bytes cannot be decoded as an image.
 */
expect fun decodeAvatarPreview(
    sourceBytes: ByteArray,
    maxDimension: Int = 1080
): DecodedAvatarPreview?

/**
 * Crops [sourceBytes] using EXIF-normalized coordinates computed from [cropParams], scales the
 * square result to [outputSizePx] x [outputSizePx], and encodes it as JPEG at [jpegQuality] (1..100).
 */
expect fun cropAndCompressAvatar(
    sourceBytes: ByteArray,
    cropParams: AvatarCropParams = AvatarCropParams.CENTERED,
    outputSizePx: Int = 512,
    jpegQuality: Int = 88
): ByteArray?
