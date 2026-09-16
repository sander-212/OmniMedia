package dev.sander212.omnimedia.features.media.data.mapper

import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.domain.model.CastMember
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail

fun MediaDetailDto.toDomain(): MediaDetail {
    val baseImageUrl = "https://image.tmdb.org/t/p/w185"

    val trailer = videos?.results?.firstOrNull {
        it.site.equals("YouTube", ignoreCase = true) &&
                it.type.equals("Trailer", ignoreCase = true)
    }

    val rawDate = releaseDate ?: firstAirDate ?: ""
    val year = if (rawDate.length >= 4) rawDate.take(4) else "N/A"

    val directorObj = credits?.crew?.firstOrNull {
        it.job.equals("Director", ignoreCase = true) || it.job.equals("Executive Producer", ignoreCase = true)
    }

    return MediaDetail(
        id = id,
        overview = overview?.takeIf { it.isNotBlank() } ?: "Synopsis is not available.",
        genres = genres?.map { it.name } ?: emptyList(),
        cast = credits?.cast?.take(15)?.map { castDto ->
            CastMember(
                name = castDto.name,
                role = castDto.character ?: "Unknown Role",
                imageUrl = castDto.profilePath?.let { "$baseImageUrl$it" }
            )
        } ?: emptyList(),
        trailerKey = trailer?.key,
        releaseYear = year,
        director = directorObj?.name,
        voteCount = voteCount ?: 0
    )
}