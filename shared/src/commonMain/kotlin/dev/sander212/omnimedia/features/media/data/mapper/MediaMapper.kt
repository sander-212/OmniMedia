package dev.sander212.omnimedia.features.media.data.mapper

import dev.sander212.omnimedia.features.media.data.remote.dto.TmdbMediaDto
import dev.sander212.omnimedia.features.media.domain.model.MediaItem
import kotlin.math.round

fun TmdbMediaDto.toDomain(): MediaItem {
    val baseImageUrl = "https://image.tmdb.org/t/p/w500"

    val displayTitle = title ?: name ?: "Unknown"

    val formattedRating = voteAverage?.let {
        (round(it * 10) / 10).toString()
    } ?: "0.0"

    return MediaItem(
        id = id,
        title = displayTitle,
        posterUrl = posterPath?.let { "$baseImageUrl$it" } ?: "",
        rating = formattedRating
    )
}