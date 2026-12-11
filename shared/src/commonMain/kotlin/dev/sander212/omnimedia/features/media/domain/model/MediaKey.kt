package dev.sander212.omnimedia.features.media.domain.model

/**
 * Canonical identifiers that distinguish TMDb Movies from TV Series even when their
 * numeric IDs overlap (including Anime Movies vs Anime TV Series).
 */
object MediaKey {
    fun canonical(id: Int, isMovie: Boolean): String =
        "${if (isMovie) "MOVIE" else "TV"}_$id"

    /**
     * Firestore document key for `media_stats` and `reviews`:
     * - Regular Movie   -> "MOVIE_{id}"
     * - Regular Series  -> "SERIAL_{id}"
     * - Anime TV Series -> "ANIME_{id}" (preserves existing Firestore records)
     * - Anime Movie     -> "ANIME_MOVIE_{id}" (eliminates collision with Anime TV Series)
     */
    fun reviewKey(id: Int, mediaType: MediaType, isMovie: Boolean): String = when {
        mediaType == MediaType.ANIME && isMovie -> "ANIME_MOVIE_$id"
        mediaType == MediaType.ANIME -> "ANIME_$id"
        isMovie -> "MOVIE_$id"
        else -> "SERIAL_$id"
    }

    fun resolveIsMovie(isMovie: Boolean?, mediaTypeRaw: String): Boolean =
        isMovie ?: (mediaTypeRaw.equals(MediaType.MOVIE.name, ignoreCase = true))

    fun resolveIsMovie(isMovie: Boolean?, mediaType: MediaType): Boolean =
        isMovie ?: (mediaType == MediaType.MOVIE)
}
