package dev.sander212.omnimedia.features.library.domain.model

import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaKey

data class LibraryItem(
    val mediaId: Int,
    val title: String,
    val posterUrl: String,
    val rating: String,
    val mediaType: String, // "MOVIE", "SERIAL" або "ANIME"
    val listType: LibraryListType,
    val addedAt: Long,
    val isMovie: Boolean? = null
) {
    val resolvedIsMovie: Boolean
        get() = MediaKey.resolveIsMovie(isMovie, mediaType)

    val canonicalKey: String
        get() = MediaKey.canonical(mediaId, resolvedIsMovie)
}