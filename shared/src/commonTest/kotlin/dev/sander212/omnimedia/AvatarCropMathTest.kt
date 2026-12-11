package dev.sander212.omnimedia

import dev.sander212.omnimedia.core.utils.AvatarCropMath
import dev.sander212.omnimedia.core.utils.AvatarCropParams
import dev.sander212.omnimedia.core.utils.AvatarUrlUtils
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AvatarCropMathTest {

    private fun assertApprox(expected: Float, actual: Float, tolerance: Float = 0.01f) {
        assertTrue(
            abs(expected - actual) <= tolerance,
            "Expected $expected ± $tolerance but was $actual"
        )
    }

    @Test
    fun centeredLandscapeCropSelectsExactCenterSquare() {
        val rect = AvatarCropMath.computeCropRect(
            imageWidth = 2000,
            imageHeight = 1000,
            params = AvatarCropParams.CENTERED
        )
        assertApprox(500f, rect.left)
        assertApprox(0f, rect.top)
        assertApprox(1000f, rect.size)
    }

    @Test
    fun centeredPortraitCropSelectsExactCenterSquare() {
        val rect = AvatarCropMath.computeCropRect(
            imageWidth = 1000,
            imageHeight = 2000,
            params = AvatarCropParams.CENTERED
        )
        assertApprox(0f, rect.left)
        assertApprox(500f, rect.top)
        assertApprox(1000f, rect.size)
    }

    @Test
    fun panningLandscapeToEdgesClampsExactlyToImageBounds() {
        val leftMost = AvatarCropMath.computeCropRect(
            imageWidth = 2000,
            imageHeight = 1000,
            params = AvatarCropParams(scale = 1f, normalizedOffsetX = 99f, normalizedOffsetY = 99f)
        )
        assertApprox(0f, leftMost.left)
        assertApprox(0f, leftMost.top)
        assertApprox(1000f, leftMost.size)

        val rightMost = AvatarCropMath.computeCropRect(
            imageWidth = 2000,
            imageHeight = 1000,
            params = AvatarCropParams(scale = 1f, normalizedOffsetX = -99f, normalizedOffsetY = -99f)
        )
        assertApprox(1000f, rightMost.left)
        assertApprox(0f, rightMost.top)
        assertApprox(1000f, rightMost.size)
    }

    @Test
    fun zoomedPortraitCropCoversQuarterAreaAndClampsProperly() {
        val centeredZoom = AvatarCropMath.computeCropRect(
            imageWidth = 1000,
            imageHeight = 2000,
            params = AvatarCropParams(scale = 2f, normalizedOffsetX = 0f, normalizedOffsetY = 0f)
        )
        assertApprox(250f, centeredZoom.left)
        assertApprox(750f, centeredZoom.top)
        assertApprox(500f, centeredZoom.size)

        val topLeftZoom = AvatarCropMath.computeCropRect(
            imageWidth = 1000,
            imageHeight = 2000,
            params = AvatarCropParams(scale = 2f, normalizedOffsetX = 5f, normalizedOffsetY = 5f)
        )
        assertApprox(0f, topLeftZoom.left)
        assertApprox(0f, topLeftZoom.top)
        assertApprox(500f, topLeftZoom.size)
    }

    @Test
    fun transformGestureZoomsAndPansWithinSafeBounds() {
        val next = AvatarCropMath.applyTransformGesture(
            current = AvatarCropParams.CENTERED,
            imageWidth = 1600,
            imageHeight = 1200,
            viewportSizePx = 300f,
            centroidX = 150f,
            centroidY = 150f,
            panX = 60f,
            panY = -30f,
            zoomChange = 2f
        )
        assertApprox(2f, next.scale)
        assertApprox(0.2f, next.normalizedOffsetX)
        assertApprox(-0.1f, next.normalizedOffsetY)

        // NaN or extreme values are safely clamped.
        val safe = AvatarCropMath.clamp(
            params = AvatarCropParams(scale = Float.NaN, normalizedOffsetX = Float.POSITIVE_INFINITY, normalizedOffsetY = -50f),
            imageWidth = 800,
            imageHeight = 800
        )
        assertEquals(AvatarCropParams.CENTERED, safe)
    }

    @Test
    fun extractOwnAvatarStoragePathHandlesAllFirebaseStorageFormatsSafely() {
        val uid = "user123"
        val versionedUrl =
            "https://firebasestorage.googleapis.com/v0/b/omnimedia-8d0bf.firebasestorage.app/o/avatars%2Fuser123_1760000000000.jpg?alt=media&token=abc"
        assertEquals(
            "avatars/user123_1760000000000.jpg",
            AvatarUrlUtils.extractOwnAvatarStoragePath(uid, versionedUrl)
        )

        val legacyUrl =
            "https://firebasestorage.googleapis.com/v0/b/omnimedia-8d0bf.appspot.com/o/avatars%2Fuser123.jpg?alt=media&token=xyz"
        assertEquals(
            "avatars/user123.jpg",
            AvatarUrlUtils.extractOwnAvatarStoragePath(uid, legacyUrl)
        )

        // Must NOT match another user whose UID shares the same prefix.
        val otherUserPrefixUrl =
            "https://firebasestorage.googleapis.com/v0/b/omnimedia-8d0bf.firebasestorage.app/o/avatars%2Fuser1234_999.jpg?alt=media"
        assertNull(AvatarUrlUtils.extractOwnAvatarStoragePath(uid, otherUserPrefixUrl))

        // Must NOT match external URLs (Google Photos or ui-avatars).
        assertNull(AvatarUrlUtils.extractOwnAvatarStoragePath(uid, "https://lh3.googleusercontent.com/a/avatar"))
        assertNull(AvatarUrlUtils.extractOwnAvatarStoragePath(uid, AvatarUrlUtils.buildFallbackAvatarUrl("Alex")))
    }

    @Test
    fun fallbackAvatarUrlEncodesSpacesAndUnicodeSafely() {
        val url = AvatarUrlUtils.buildFallbackAvatarUrl("Олександр #1")
        assertTrue(url.startsWith("https://ui-avatars.com/api/?name="))
        assertFalse(url.contains(" "))
        assertFalse(url.contains("#"))
        assertTrue(AvatarUrlUtils.isFallbackAvatarUrl(url))
        assertFalse(AvatarUrlUtils.isFallbackAvatarUrl("https://firebasestorage.googleapis.com/v0/b/x/o/avatars%2Fu.jpg"))
    }
}
