package dev.sander212.omnimedia.features.media.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MediaDetailDto(
    val id: Int,
    val overview: String? = null,
    val genres: List<GenreDto>? = null,
    val credits: CreditsDto? = null,
    val videos: VideosDto? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_count") val voteCount: Int? = null
)

@Serializable
data class GenreDto(
    val name: String
)

@Serializable
data class CreditsDto(
    val cast: List<CastDto>? = null,
    val crew: List<CrewDto>? = null
)

@Serializable
data class CastDto(
    val name: String,
    val character: String? = null,
    @SerialName("profile_path") val profilePath: String? = null
)
@Serializable
data class CrewDto(
    val name: String,
    val job: String
)

@Serializable
data class VideosDto(val results: List<VideoDto>? = null)

@Serializable
data class VideoDto(
    val site: String,
    val type: String,
    val key: String
)