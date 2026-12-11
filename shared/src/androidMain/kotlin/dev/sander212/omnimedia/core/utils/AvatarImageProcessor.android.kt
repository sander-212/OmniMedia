package dev.sander212.omnimedia.core.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.media.ExifInterface
import androidx.compose.ui.graphics.asImageBitmap
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt

actual fun decodeAvatarPreview(
    sourceBytes: ByteArray,
    maxDimension: Int
): DecodedAvatarPreview? {
    if (sourceBytes.isEmpty()) return null
    val orientedBitmap = decodeOrientedBitmap(sourceBytes, maxDimension.coerceAtLeast(256)) ?: return null
    return try {
        val imageBitmap = orientedBitmap.asImageBitmap()
        DecodedAvatarPreview(
            bitmap = imageBitmap,
            width = orientedBitmap.width,
            height = orientedBitmap.height
        )
    } catch (_: Throwable) {
        orientedBitmap.recycle()
        null
    }
}

actual fun cropAndCompressAvatar(
    sourceBytes: ByteArray,
    cropParams: AvatarCropParams,
    outputSizePx: Int,
    jpegQuality: Int
): ByteArray? {
    if (sourceBytes.isEmpty()) return null
    val targetSize = outputSizePx.coerceIn(128, 1024)
    val safeQuality = jpegQuality.coerceIn(50, 98)
    // Decode up to 2048px so even 4x zoom remains crisp when downscaled to 512x512.
    val decodeMaxDimension = max(targetSize * 4, 2048)
    val sourceBitmap = decodeOrientedBitmap(sourceBytes, decodeMaxDimension) ?: return null
    var outputBitmap: Bitmap? = null

    return try {
        val cropRect = AvatarCropMath.computeCropRect(
            imageWidth = sourceBitmap.width,
            imageHeight = sourceBitmap.height,
            params = cropParams
        )
        if (cropRect.size <= 0f) return null

        val srcLeft = cropRect.left.roundToInt().coerceIn(0, (sourceBitmap.width - 1).coerceAtLeast(0))
        val srcTop = cropRect.top.roundToInt().coerceIn(0, (sourceBitmap.height - 1).coerceAtLeast(0))
        val srcRight = (cropRect.left + cropRect.size).roundToInt().coerceIn(srcLeft + 1, sourceBitmap.width)
        val srcBottom = (cropRect.top + cropRect.size).roundToInt().coerceIn(srcTop + 1, sourceBitmap.height)

        outputBitmap = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(outputBitmap)
        // Neutral dark backdrop prevents transparent PNG regions from rendering with harsh artifacts.
        canvas.drawColor(Color.rgb(30, 30, 30))

        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
        canvas.drawBitmap(
            sourceBitmap,
            Rect(srcLeft, srcTop, srcRight, srcBottom),
            RectF(0f, 0f, targetSize.toFloat(), targetSize.toFloat()),
            paint
        )

        val stream = ByteArrayOutputStream(targetSize * targetSize / 4)
        val ok = outputBitmap.compress(Bitmap.CompressFormat.JPEG, safeQuality, stream)
        if (ok) stream.toByteArray().takeIf { it.isNotEmpty() } else null
    } catch (_: Throwable) {
        null
    } finally {
        outputBitmap?.recycle()
        sourceBitmap.recycle()
    }
}

private fun decodeOrientedBitmap(sourceBytes: ByteArray, maxDimension: Int): Bitmap? {
    return try {
        val boundsOptions = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, boundsOptions)
        val rawWidth = boundsOptions.outWidth
        val rawHeight = boundsOptions.outHeight
        if (rawWidth <= 0 || rawHeight <= 0) return null

        var sampleSize = 1
        while ((rawWidth / (sampleSize * 2)) >= maxDimension || (rawHeight / (sampleSize * 2)) >= maxDimension) {
            sampleSize *= 2
        }

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeByteArray(sourceBytes, 0, sourceBytes.size, decodeOptions)
            ?: return null

        val orientation = readExifOrientation(sourceBytes)
        val matrix = createExifMatrix(orientation)

        val maxCurrent = max(decoded.width, decoded.height)
        val needsScaleDown = maxCurrent > maxDimension
        if (needsScaleDown) {
            val scale = maxDimension.toFloat() / maxCurrent.toFloat()
            matrix.postScale(scale, scale)
        }

        if (matrix.isIdentity) {
            decoded
        } else {
            val transformed = Bitmap.createBitmap(
                decoded,
                0,
                0,
                decoded.width,
                decoded.height,
                matrix,
                true
            )
            if (transformed !== decoded) {
                decoded.recycle()
            }
            transformed
        }
    } catch (_: Throwable) {
        null
    }
}

private fun readExifOrientation(sourceBytes: ByteArray): Int {
    return try {
        ByteArrayInputStream(sourceBytes).use { input ->
            ExifInterface(input).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }
    } catch (_: Throwable) {
        ExifInterface.ORIENTATION_NORMAL
    }
}

private fun createExifMatrix(orientation: Int): Matrix {
    val matrix = Matrix()
    when (orientation) {
        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.setScale(-1f, 1f)
        ExifInterface.ORIENTATION_ROTATE_180 -> matrix.setRotate(180f)
        ExifInterface.ORIENTATION_FLIP_VERTICAL -> {
            matrix.setRotate(180f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_TRANSPOSE -> {
            matrix.setRotate(90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_90 -> matrix.setRotate(90f)
        ExifInterface.ORIENTATION_TRANSVERSE -> {
            matrix.setRotate(-90f)
            matrix.postScale(-1f, 1f)
        }
        ExifInterface.ORIENTATION_ROTATE_270 -> matrix.setRotate(-90f)
    }
    return matrix
}
