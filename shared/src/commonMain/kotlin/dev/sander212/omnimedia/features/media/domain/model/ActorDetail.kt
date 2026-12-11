package dev.sander212.omnimedia.features.media.domain.model

import androidx.compose.runtime.Immutable

@Immutable
data class ActorCredit(
    val media: MediaPreview,
    val character: String,
    val releaseYear: String,
    val popularity: Double,
    val voteCount: Int
)

@Immutable
data class ActorDetail(
    val id: Int,
    val name: String,
    val profileUrl: String?,
    val biography: String?,
    val birthday: String?,
    val deathday: String?,
    val placeOfBirth: String?,
    val knownForDepartment: String?,
    val credits: List<ActorCredit>
)
