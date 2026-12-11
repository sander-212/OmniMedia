package dev.sander212.omnimedia.core.utils

import androidx.compose.runtime.Immutable
import kotlin.math.max
import kotlin.math.min

/**
 * Normalized crop transform for a circular 1:1 avatar viewport.
 *
 * - [scale] is in [MIN_SCALE]..[MAX_SCALE], where 1.0 fits the shorter side of the image
 *   exactly to the viewport (ContentScale.Crop baseline).
 * - [normalizedOffsetX] and [normalizedOffsetY] are image center translations measured in
 *   fractions of the square viewport side length (positive X moves the image right, showing
 *   more of the left side; positive Y moves the image down, showing more of the top side).
 */
@Immutable
data class AvatarCropParams(
    val scale: Float = MIN_SCALE,
    val normalizedOffsetX: Float = 0f,
    val normalizedOffsetY: Float = 0f
) {
    companion object {
        const val MIN_SCALE = 1f
        const val MAX_SCALE = 4f
        val CENTERED = AvatarCropParams()
    }
}

/**
 * Pixel crop square inside an EXIF-normalized source image.
 */
data class AvatarCropRect(
    val left: Float,
    val top: Float,
    val size: Float
)

object AvatarCropMath {

    /**
     * Maximum allowed normalized pan offsets so the image always covers the entire 1:1 viewport
     * with no empty background margins.
     */
    fun maxNormalizedOffsets(
        imageWidth: Int,
        imageHeight: Int,
        scale: Float
    ): Pair<Float, Float> {
        if (imageWidth <= 0 || imageHeight <= 0) return 0f to 0f
        val clampedScale = scale.coerceIn(AvatarCropParams.MIN_SCALE, AvatarCropParams.MAX_SCALE)
        val minSide = min(imageWidth, imageHeight).toFloat()
        val displayWidthRatio = (imageWidth.toFloat() / minSide) * clampedScale
        val displayHeightRatio = (imageHeight.toFloat() / minSide) * clampedScale
        val maxX = ((displayWidthRatio - 1f) / 2f).coerceAtLeast(0f)
        val maxY = ((displayHeightRatio - 1f) / 2f).coerceAtLeast(0f)
        return maxX to maxY
    }

    fun clamp(
        params: AvatarCropParams,
        imageWidth: Int,
        imageHeight: Int
    ): AvatarCropParams {
        val safeScale = if (params.scale.isFinite()) {
            params.scale.coerceIn(AvatarCropParams.MIN_SCALE, AvatarCropParams.MAX_SCALE)
        } else {
            AvatarCropParams.MIN_SCALE
        }
        val (maxX, maxY) = maxNormalizedOffsets(imageWidth, imageHeight, safeScale)
        val safeX = if (params.normalizedOffsetX.isFinite()) {
            params.normalizedOffsetX.coerceIn(-maxX, maxX)
        } else {
            0f
        }.let { if (it == 0f) 0f else it }
        val safeY = if (params.normalizedOffsetY.isFinite()) {
            params.normalizedOffsetY.coerceIn(-maxY, maxY)
        } else {
            0f
        }.let { if (it == 0f) 0f else it }
        return AvatarCropParams(
            scale = safeScale,
            normalizedOffsetX = safeX,
            normalizedOffsetY = safeY
        )
    }

    /**
     * Applies pan and pinch-zoom around the gesture centroid inside a square viewport of size
     * [viewportSizePx] and clamps the result within valid image bounds.
     */
    fun applyTransformGesture(
        current: AvatarCropParams,
        imageWidth: Int,
        imageHeight: Int,
        viewportSizePx: Float,
        centroidX: Float,
        centroidY: Float,
        panX: Float,
        panY: Float,
        zoomChange: Float
    ): AvatarCropParams {
        if (viewportSizePx <= 0f || imageWidth <= 0 || imageHeight <= 0) {
            return clamp(current, imageWidth, imageHeight)
        }
        val safeCurrent = clamp(current, imageWidth, imageHeight)
        val safeZoom = if (zoomChange.isFinite() && zoomChange > 0f) zoomChange else 1f
        val nextScale = (safeCurrent.scale * safeZoom)
            .coerceIn(AvatarCropParams.MIN_SCALE, AvatarCropParams.MAX_SCALE)
        val actualZoomFactor = nextScale / safeCurrent.scale

        val focalNormX = (centroidX - viewportSizePx / 2f) / viewportSizePx
        val focalNormY = (centroidY - viewportSizePx / 2f) / viewportSizePx

        val nextNormX = (safeCurrent.normalizedOffsetX - focalNormX) * actualZoomFactor +
            focalNormX + (panX / viewportSizePx)
        val nextNormY = (safeCurrent.normalizedOffsetY - focalNormY) * actualZoomFactor +
            focalNormY + (panY / viewportSizePx)

        return clamp(
            params = AvatarCropParams(
                scale = nextScale,
                normalizedOffsetX = nextNormX,
                normalizedOffsetY = nextNormY
            ),
            imageWidth = imageWidth,
            imageHeight = imageHeight
        )
    }

    /**
     * Converts normalized [params] into the exact square crop region in source image pixels.
     */
    fun computeCropRect(
        imageWidth: Int,
        imageHeight: Int,
        params: AvatarCropParams
    ): AvatarCropRect {
        if (imageWidth <= 0 || imageHeight <= 0) {
            return AvatarCropRect(left = 0f, top = 0f, size = 0f)
        }
        val clamped = clamp(params, imageWidth, imageHeight)
        val minSide = min(imageWidth, imageHeight).toFloat()
        val cropSize = (minSide / clamped.scale).coerceIn(1f, minSide)

        val centerX = imageWidth / 2f - clamped.normalizedOffsetX * cropSize
        val centerY = imageHeight / 2f - clamped.normalizedOffsetY * cropSize

        val maxLeft = max(0f, imageWidth.toFloat() - cropSize)
        val maxTop = max(0f, imageHeight.toFloat() - cropSize)

        val left = (centerX - cropSize / 2f).coerceIn(0f, maxLeft)
        val top = (centerY - cropSize / 2f).coerceIn(0f, maxTop)

        return AvatarCropRect(left = left, top = top, size = cropSize)
    }
}

object AvatarUrlUtils {
    private const val UI_AVATARS_HOST = "ui-avatars.com"

    fun buildFallbackAvatarUrl(username: String): String {
        val safeName = username.trim().ifBlank { "User" }
        val encodedName = encodeQueryComponent(safeName)
        return "https://$UI_AVATARS_HOST/api/?name=$encodedName&background=5A75B3&color=fff&size=256"
    }

    fun isFallbackAvatarUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return true
        return url.contains(UI_AVATARS_HOST, ignoreCase = true)
    }

    /**
     * Extracts the Firebase Storage object path if and only if [avatarUrl] points to an avatar
     * belonging to [uid]. Rejects external URLs (Google Photos, ui-avatars) and other users' paths.
     */
    fun extractOwnAvatarStoragePath(uid: String, avatarUrl: String?): String? {
        if (uid.isBlank() || avatarUrl.isNullOrBlank()) return null
        val isFirebaseStorageUrl = avatarUrl.contains("firebasestorage.googleapis.com", ignoreCase = true) ||
            avatarUrl.contains("storage.googleapis.com", ignoreCase = true) ||
            avatarUrl.contains("firebasestorage.app", ignoreCase = true)
        if (!isFirebaseStorageUrl) return null

        val marker = "/o/"
        val idx = avatarUrl.indexOf(marker)
        if (idx < 0) return null
        val encoded = avatarUrl.substring(idx + marker.length).substringBefore("?")
        if (encoded.isBlank()) return null

        val decoded = decodePercentPath(encoded)
        return decoded.takeIf { isOwnAvatarPath(uid, it) }
    }

    fun isOwnAvatarPath(uid: String, storagePath: String?): Boolean {
        if (uid.isBlank() || storagePath.isNullOrBlank()) return false
        val normalized = storagePath.trimStart('/')
        return normalized == "avatars/$uid.jpg" ||
            normalized.startsWith("avatars/${uid}_") ||
            normalized.startsWith("avatars/$uid/")
    }

    fun decodePercentPath(encoded: String): String {
        val bytes = ArrayList<Byte>(encoded.length)
        var i = 0
        while (i < encoded.length) {
            if (encoded[i] == '%' && i + 2 < encoded.length) {
                val hex = encoded.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    bytes.add(hex.toByte())
                    i += 3
                    continue
                }
            }
            val chBytes = encoded[i].toString().encodeToByteArray()
            for (b in chBytes) bytes.add(b)
            i++
        }
        return bytes.toByteArray().decodeToString()
    }

    fun encodeQueryComponent(value: String): String {
        val utf8 = value.encodeToByteArray()
        val sb = StringBuilder(utf8.size * 2)
        val hexDigits = "0123456789ABCDEF"
        for (byte in utf8) {
            val unsigned = byte.toInt() and 0xFF
            val ch = unsigned.toChar()
            val isUnreserved = (ch in 'A'..'Z') ||
                (ch in 'a'..'z') ||
                (ch in '0'..'9') ||
                ch == '-' || ch == '_' || ch == '.' || ch == '~'
            if (isUnreserved) {
                sb.append(ch)
            } else {
                sb.append('%')
                sb.append(hexDigits[unsigned shr 4])
                sb.append(hexDigits[unsigned and 0x0F])
            }
        }
        return sb.toString()
    }
}
