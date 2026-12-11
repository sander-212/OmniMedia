package dev.sander212.omnimedia.core.utils

import androidx.compose.ui.graphics.toComposeImageBitmap
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import org.jetbrains.skia.Image
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.UIColor
import platform.UIKit.UIGraphicsBeginImageContextWithOptions
import platform.UIKit.UIGraphicsEndImageContext
import platform.UIKit.UIGraphicsGetImageFromCurrentImageContext
import platform.UIKit.UIImage
import platform.UIKit.UIImageJPEGRepresentation
import platform.UIKit.UIRectFill
import platform.posix.memcpy
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalForeignApi::class)
actual fun decodeAvatarPreview(
    sourceBytes: ByteArray,
    maxDimension: Int
): DecodedAvatarPreview? {
    if (sourceBytes.isEmpty()) return null
    val uiImage = UIImage.imageWithData(sourceBytes.toNSData()) ?: return null
    val (rawW, rawH) = uiImage.size.useContents { width to height }
    if (rawW <= 0.0 || rawH <= 0.0) return null

    val limit = maxDimension.coerceAtLeast(256).toDouble()
    val scaleDown = if (max(rawW, rawH) > limit) limit / max(rawW, rawH) else 1.0
    val targetW = (rawW * scaleDown).roundToInt().coerceAtLeast(1)
    val targetH = (rawH * scaleDown).roundToInt().coerceAtLeast(1)

    UIGraphicsBeginImageContextWithOptions(
        CGSizeMake(targetW.toDouble(), targetH.toDouble()),
        true,
        1.0
    )
    val rendered = try {
        UIColor.colorWithRed(
            red = 30.0 / 255.0,
            green = 30.0 / 255.0,
            blue = 30.0 / 255.0,
            alpha = 1.0
        ).setFill()
        UIRectFill(CGRectMake(0.0, 0.0, targetW.toDouble(), targetH.toDouble()))
        // UIImage.drawInRect automatically normalizes EXIF / UIImageOrientation.
        uiImage.drawInRect(CGRectMake(0.0, 0.0, targetW.toDouble(), targetH.toDouble()))
        UIGraphicsGetImageFromCurrentImageContext()
    } finally {
        UIGraphicsEndImageContext()
    } ?: return null

    val encoded = UIImageJPEGRepresentation(rendered, 0.92)?.toByteArray() ?: return null
    if (encoded.isEmpty()) return null

    return try {
        val skiaImage = Image.makeFromEncoded(encoded)
        DecodedAvatarPreview(
            bitmap = skiaImage.toComposeImageBitmap(),
            width = targetW,
            height = targetH
        )
    } catch (_: Throwable) {
        null
    }
}

@OptIn(ExperimentalForeignApi::class)
actual fun cropAndCompressAvatar(
    sourceBytes: ByteArray,
    cropParams: AvatarCropParams,
    outputSizePx: Int,
    jpegQuality: Int
): ByteArray? {
    if (sourceBytes.isEmpty()) return null
    val uiImage = UIImage.imageWithData(sourceBytes.toNSData()) ?: return null
    val (imgW, imgH) = uiImage.size.useContents { width to height }
    if (imgW <= 0.0 || imgH <= 0.0) return null

    val targetSize = outputSizePx.coerceIn(128, 1024)
    val safeQuality = jpegQuality.coerceIn(50, 98).toDouble() / 100.0

    val cropRect = AvatarCropMath.computeCropRect(
        imageWidth = imgW.roundToInt().coerceAtLeast(1),
        imageHeight = imgH.roundToInt().coerceAtLeast(1),
        params = cropParams
    )
    if (cropRect.size <= 0f) return null

    val scaleFactor = targetSize.toDouble() / cropRect.size.toDouble()
    val drawX = -cropRect.left.toDouble() * scaleFactor
    val drawY = -cropRect.top.toDouble() * scaleFactor
    val drawW = imgW * scaleFactor
    val drawH = imgH * scaleFactor

    UIGraphicsBeginImageContextWithOptions(
        CGSizeMake(targetSize.toDouble(), targetSize.toDouble()),
        true,
        1.0
    )
    val croppedImage = try {
        UIColor.colorWithRed(
            red = 30.0 / 255.0,
            green = 30.0 / 255.0,
            blue = 30.0 / 255.0,
            alpha = 1.0
        ).setFill()
        UIRectFill(CGRectMake(0.0, 0.0, targetSize.toDouble(), targetSize.toDouble()))
        uiImage.drawInRect(CGRectMake(drawX, drawY, drawW, drawH))
        UIGraphicsGetImageFromCurrentImageContext()
    } finally {
        UIGraphicsEndImageContext()
    } ?: return null

    return UIImageJPEGRepresentation(croppedImage, safeQuality)
        ?.toByteArray()
        ?.takeIf { it.isNotEmpty() }
}

@OptIn(ExperimentalForeignApi::class)
private fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { pinned ->
        NSData.create(
            bytes = pinned.addressOf(0),
            length = size.toULong()
        )
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    if (size <= 0) return ByteArray(0)
    val bytesPtr = bytes ?: return ByteArray(0)
    return ByteArray(size).apply {
        usePinned { pinned ->
            memcpy(pinned.addressOf(0), bytesPtr, length)
        }
    }
}
