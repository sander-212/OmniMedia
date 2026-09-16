package dev.sander212.omnimedia.features.media.data.mapper

import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.domain.model.CastMember
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail

fun MediaDetailDto.toDomain(): MediaDetail {
    val baseImageUrl = "https://image.tmdb.org/t/p/w185"

    return MediaDetail(
        id = id,
        overview = overview?.takeIf { it.isNotBlank() } ?: "Synopsis is not available.",
        genres = genres?.map { it.name } ?: emptyList(),
        cast = credits?.cast?.take(10)?.map { castDto ->
            CastMember(
                name = castDto.name,
                role = castDto.character ?: "Unknown Role",
                imageUrl = castDto.profilePath?.let { "$baseImageUrl$it" }
            )
        } ?: emptyList()
    )
}