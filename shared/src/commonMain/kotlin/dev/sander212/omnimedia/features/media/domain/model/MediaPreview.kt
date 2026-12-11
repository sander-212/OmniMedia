package dev.sander212.omnimedia.features.media.domain.model

import dev.sander212.omnimedia.core.utils.PlatformSerializable

data class MediaPreview(
    val id: Int,
    val title: String,
    val posterUrl: String,
    val rating: String,
    val isMovie: Boolean,
    val mediaType: MediaType
) : PlatformSerializable {
    val canonicalKey: String
        get() = MediaKey.canonical(id, isMovie)

    val reviewKey: String
        get() = MediaKey.reviewKey(id, mediaType, isMovie)
}