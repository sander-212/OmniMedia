package dev.sander212.omnimedia.features.media.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MediaDetailDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val overview: String? = null,
    val genres: List<GenreDto>? = null,
    val credits: CreditsDto? = null,
    val videos: VideosDto? = null,
    val translations: TranslationsWrapperDto? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null,
    @SerialName("vote_count") val voteCount: Int? = null,
    val runtime: Int? = null,
    @SerialName("episode_run_time") val episodeRunTime: List<Int>? = null
)

@Serializable
data class GenreDto(
    val id: Int? = null,
    val name: String
)

@Serializable
data class CreditsDto(
    val cast: List<CastDto>? = null,
    val crew: List<CrewDto>? = null
)

@Serializable
data class CastDto(
    val id: Int = 0,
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
    val key: String,
    @SerialName("iso_639_1") val iso6391: String? = null,
    val official: Boolean? = null
)

@Serializable
data class TranslationsWrapperDto(
    val translations: List<TranslationDto>? = null
)

@Serializable
data class TranslationDto(
    @SerialName("iso_639_1") val iso6391: String? = null,
    @SerialName("iso_3166_1") val iso31661: String? = null,
    val data: TranslationDataDto? = null
)

@Serializable
data class TranslationDataDto(
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null
)
