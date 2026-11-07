package dev.sander212.omnimedia.features.media.domain.model

data class SearchFilters(
    val genres: Set<Int> = emptySet(),
    val decades: Set<Int> = emptySet(),
    val exactYear: String = "",
    val certification: String? = null
)
