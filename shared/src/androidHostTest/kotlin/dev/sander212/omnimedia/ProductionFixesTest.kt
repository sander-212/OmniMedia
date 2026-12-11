package dev.sander212.omnimedia

import dev.sander212.omnimedia.core.deeplink.DeepLinkDestination
import dev.sander212.omnimedia.core.deeplink.DeepLinkHandler
import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.presentation.detail.MediaDetailScreen
import dev.sander212.omnimedia.features.media.presentation.list.MediaListScreen
import dev.sander212.omnimedia.features.review.domain.model.MediaReview
import dev.sander212.omnimedia.features.review.presentation.MediaReviewsScreen
import dev.sander212.omnimedia.features.review.presentation.WriteReviewScreen
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class ProductionFixesTest {

    @Test
    fun mediaKeysSeparateMoviesSeriesAndAnimeMoviesWithSameNumericId() {
        val movieKey = MediaKey.canonical(1396, isMovie = true)
        val tvKey = MediaKey.canonical(1396, isMovie = false)
        assertNotEquals(movieKey, tvKey)
        assertEquals("MOVIE_1396", movieKey)
        assertEquals("TV_1396", tvKey)

        val animeTvReviewKey = MediaKey.reviewKey(1429, MediaType.ANIME, isMovie = false)
        val animeMovieReviewKey = MediaKey.reviewKey(1429, MediaType.ANIME, isMovie = true)
        val movieReviewKey = MediaKey.reviewKey(1429, MediaType.MOVIE, isMovie = true)
        val seriesReviewKey = MediaKey.reviewKey(1429, MediaType.SERIAL, isMovie = false)

        assertEquals("ANIME_1429", animeTvReviewKey)
        assertEquals("ANIME_MOVIE_1429", animeMovieReviewKey)
        assertEquals("MOVIE_1429", movieReviewKey)
        assertEquals("SERIAL_1429", seriesReviewKey)
        assertEquals(4, setOf(animeTvReviewKey, animeMovieReviewKey, movieReviewKey, seriesReviewKey).size)
    }

    @Test
    fun voyagerScreensSurviveJavaObjectSerializationOnAndroid() {
        val preview = MediaPreview(
            id = 1396,
            title = "Breaking Bad",
            posterUrl = "https://image.tmdb.org/t/p/w500/poster.jpg",
            rating = "8.9",
            isMovie = false,
            mediaType = MediaType.SERIAL
        )
        val review = MediaReview(
            id = "SERIAL_1396_u1",
            mediaId = 1396,
            mediaType = MediaType.SERIAL,
            mediaTitle = "Breaking Bad",
            mediaYear = "2008",
            posterUrl = preview.posterUrl,
            userId = "u1",
            username = "tester",
            userAvatarUrl = null,
            rating = 10,
            text = "Masterpiece",
            containsSpoilers = false,
            likesCount = 3,
            createdAt = 123456L,
            isMovie = false
        )

        val screens = listOf(
            MediaDetailScreen(preview),
            WriteReviewScreen(preview, releaseYear = "2008", initialRating = 9, initialText = "Nice", initialSpoilers = true),
            MediaReviewsScreen(preview, initialReviews = listOf(review).subList(0, 1)),
            MediaListScreen(type = null, genreId = 28)
        )

        screens.forEach { screen ->
            val bytes = ByteArrayOutputStream().use { baos ->
                ObjectOutputStream(baos).use { oos -> oos.writeObject(screen) }
                baos.toByteArray()
            }
            val restored = ObjectInputStream(ByteArrayInputStream(bytes)).use { it.readObject() }
            assertEquals(screen::class, restored::class)
        }
    }

    @Test
    fun deepLinksParseGithubPagesPrefixAndSanitizePosterUrls() {
        assertEquals(
            true,
            DeepLinkHandler.handleUrl(
                "https://sander-212.github.io/OmniMedia/media/movie/550?title=Fight%20Club&poster=https://evil.example/x.jpg"
            )
        )
        val ghMedia = DeepLinkHandler.pendingDestination.value as DeepLinkDestination.Media
        assertEquals(550, ghMedia.mediaId)
        assertEquals(MediaType.MOVIE, ghMedia.mediaType)
        assertEquals("Fight Club", ghMedia.title)
        assertEquals("", ghMedia.posterUrl)

        assertEquals(
            true,
            DeepLinkHandler.handleUrl(
                "https://omnimedia-8d0bf.web.app/media/serial/1396?poster=/ggFHVNu6YYI5L9pCfOacjizRGt.jpg"
            )
        )
        val validPoster = DeepLinkHandler.pendingDestination.value as DeepLinkDestination.Media
        assertEquals(
            "https://image.tmdb.org/t/p/w500/ggFHVNu6YYI5L9pCfOacjizRGt.jpg",
            validPoster.posterUrl
        )

        assertEquals(
            true,
            DeepLinkHandler.handleUrl("https://sander-212.github.io/OmniMedia/party/abc-234")
        )
        val ghParty = DeepLinkHandler.pendingDestination.value as DeepLinkDestination.PartyRoom
        assertEquals("ABC234", ghParty.roomCode)
        DeepLinkHandler.consumeDestination()

        val preview = MediaPreview(550, "Fight Club", "", "8.4", true, MediaType.MOVIE)
        assertNotEquals(MediaDetailScreen(preview).key, MediaDetailScreen(preview).key)
    }
}
