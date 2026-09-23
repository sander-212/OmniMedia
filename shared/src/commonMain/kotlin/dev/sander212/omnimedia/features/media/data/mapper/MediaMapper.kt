package dev.sander212.omnimedia.features.media.data.mapper

import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponseDto
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType // Обов'язковий імпорт!
import kotlin.math.round

fun MediaListResponseDto.toDomain(): MediaPreview {
    val baseImageUrl = "https://image.tmdb.org/t/p/w500"

    val displayTitle = title ?: name ?: "Unknown"

    val formattedRating = voteAverage?.let {
        (round(it * 10) / 10).toString()
    } ?: "0.0"

    val isMovie = title != null

    val type = when {
        originalLanguage == "ja" && genreIds?.contains(16) == true -> MediaType.ANIME
        isMovie -> MediaType.MOVIE
        else -> MediaType.SERIAL
    }

    return MediaPreview(
        id = id,
        title = displayTitle,
        posterUrl = posterPath?.let { "$baseImageUrl$it" } ?: "",
        rating = formattedRating,
        isMovie = isMovie,
        mediaType = type
    )
}