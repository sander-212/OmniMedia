package dev.sander212.omnimedia.features.media.domain.model

data class MediaDetail(
    val id: Int,
    val title: String = "",
    val posterUrl: String = "",
    val rating: String = "0.0",
    val overview: String,
    val genres: List<String>,
    val cast: List<CastMember>,
    val trailerKey: String? = null,
    val releaseYear: String,
    val director: String?,
    val voteCount: Int,
    val runtimeMinutes: Int? = null
)

data class CastMember(
    val id: Int = 0,
    val name: String,
    val role: String,
    val imageUrl: String?
)