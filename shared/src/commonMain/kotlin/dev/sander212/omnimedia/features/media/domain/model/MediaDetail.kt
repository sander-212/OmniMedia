package dev.sander212.omnimedia.features.media.domain.model

data class MediaDetail(
    val id: Int,
    val overview: String,
    val genres: List<String>,
    val cast: List<CastMember>,
    val trailerKey: String? = null,
    val releaseYear: String,
    val director: String?,
    val voteCount: Int
)

data class CastMember(
    val name: String,
    val role: String,
    val imageUrl: String?
)