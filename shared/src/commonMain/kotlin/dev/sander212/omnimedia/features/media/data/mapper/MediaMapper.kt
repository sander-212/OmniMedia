package dev.sander212.omnimedia.features.media.data.mapper

import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponseDto
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import kotlin.math.round

fun MediaListResponseDto.toDomain(): MediaPreview {
    val baseImageUrl = "https://image.tmdb.org/t/p/w500"

    val displayTitle = title ?: name ?: "Unknown"

    val formattedRating = voteAverage?.let {
        (round(it * 10) / 10).toString()
    } ?: "0.0"

    val isMovie = title != null

    return MediaPreview(
        id = id,
        title = displayTitle,
        posterUrl = posterPath?.let { "$baseImageUrl$it" } ?: "",
        rating = formattedRating,
        isMovie = isMovie
    )
}