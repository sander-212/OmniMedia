package dev.sander212.omnimedia.features.media.data.remote.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class MediaListResponse(
    val page: Int,
    val results: List<MediaListResponseDto>
)

@Serializable
data class MediaListResponseDto(
    val id: Int,
    val title: String? = null,
    val name: String? = null,
    @SerialName("poster_path")
    val posterPath: String? = null,
    @SerialName("vote_average")
    val voteAverage: Double? = null,
    val popularity: Double? = null,

    @SerialName("original_language")
    val originalLanguage: String? = null,
    @SerialName("genre_ids")
    val genreIds: List<Int>? = null
)