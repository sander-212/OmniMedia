package dev.sander212.omnimedia.features.media.domain.model

data class MediaPreview(
    val id: Int,
    val title: String,
    val posterUrl: String,
    val rating: String,
    val isMovie: Boolean,
    val mediaType: MediaType
)