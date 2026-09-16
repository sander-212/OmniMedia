package dev.sander212.omnimedia.features.media.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MediaDetailDto(
    val id: Int,
    val overview: String? = null,
    val genres: List<GenreDto>? = null,
    val credits: CreditsDto? = null,
    val videos: VideosDto? = null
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

@Serializable
data class VideosDto(val results: List<VideoDto>? = null)

@Serializable
data class VideoDto(
    val site: String,
    val type: String,
    val key: String
)