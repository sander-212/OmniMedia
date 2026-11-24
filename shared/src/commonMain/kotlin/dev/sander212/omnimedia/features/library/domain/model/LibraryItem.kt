package dev.sander212.omnimedia.features.library.domain.model

import dev.sander212.omnimedia.features.library.presentation.LibraryListType

data class LibraryItem(
    val mediaId: Int,
    val title: String,
    val posterUrl: String,
    val rating: String,
    val mediaType: String, // "MOVIE", "SERIAL" або "ANIME"
    val listType: LibraryListType,
    val addedAt: Long,
    val isMovie: Boolean? = null
)