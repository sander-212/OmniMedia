package dev.sander212.omnimedia.features.discover.domain.model

import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType

enum class DiscoverRatingSource {
    TMDB,
    OMNI,
    COMBINED
}

data class DiscoverFilters(
    val categoryIndex: Int = 0, // 0 = All, 1 = Movies, 2 = Series, 3 = Anime
    val genres: Set<Int> = emptySet(),
    val decades: Set<Int> = emptySet(),
    val exactYear: String = "",
    val ratingSource: DiscoverRatingSource = DiscoverRatingSource.TMDB,
    val minRating: Double = 0.0,
    val excludeLibraryItems: Boolean = true
)

data class DiscoverCardItem(
    val id: Int,
    val title: String,
    val posterUrl: String,
    val tmdbRating: Double,
    val formattedTmdbRating: String,
    val omniRating: Double? = null,
    val formattedOmniRating: String? = null,
    val displayRating: String,
    val overview: String,
    val releaseYear: String,
    val genreIds: List<Int>,
    val isMovie: Boolean,
    val mediaType: MediaType,
    val director: String? = null,
    val runtimeMinutes: Int? = null
) {
    val mediaKey: String
        get() = MediaKey.canonical(id, isMovie)

    fun toMediaPreview(): MediaPreview {
        return MediaPreview(
            id = id,
            title = title,
            posterUrl = posterUrl,
            rating = formattedTmdbRating,
            isMovie = isMovie,
            mediaType = mediaType
        )
    }
}
