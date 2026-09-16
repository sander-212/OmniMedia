package dev.sander212.omnimedia.features.media.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MediaDetailDto(
    val id: Int,
    val overview: String? = null,
    val genres: List<GenreDto>? = null,
    val credits: CreditsDto? = null
)

@Serializable
data class GenreDto(
    val name: String
)

@Serializable
data class CreditsDto(
    val cast: List<CastDto>? = null
)

@Serializable
data class CastDto(
    val name: String,
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null
)