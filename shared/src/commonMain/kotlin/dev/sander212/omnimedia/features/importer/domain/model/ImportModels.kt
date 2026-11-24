package dev.sander212.omnimedia.features.importer.domain.model

import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview

enum class ImportSource {
    ANILIST,
    LETTERBOXD,
    SHIKIMORI,
    MYANIMELIST,
    IMDB_FILE,
    PASTE_LIST
}

enum class ImportInputMode {
    USERNAME,
    FILE,
    PASTE_TEXT
}

enum class ImportMediaTypeHint {
    AUTO,
    MOVIE,
    SERIES,
    ANIME_SERIES,
    ANIME_MOVIE
}

data class ParsedImportEntry(
    val sourceKey: String,
    val title: String,
    val alternativeTitles: List<String> = emptyList(),
    val year: Int? = null,
    val mediaTypeHint: ImportMediaTypeHint = ImportMediaTypeHint.AUTO,
    val targetList: LibraryListType = LibraryListType.WATCHED,
    val userRating: Int? = null,
    val isLiked: Boolean = false,
    val tmdbId: Int? = null,
    val imdbId: String? = null
)

data class ParsedSourceBatch(
    val source: ImportSource,
    val sourceLabel: String,
    val entries: List<ParsedImportEntry>,
    val totalDiscoveredCount: Int = entries.size,
    val wasTruncatedToCap: Boolean = false
)

data class ResolvedImportItem(
    val id: String,
    val entry: ParsedImportEntry,
    val media: MediaPreview,
    val releaseYear: String = "",
    val targetList: LibraryListType,
    val userRating: Int? = null,
    val alreadyInLibrary: Boolean = false,
    val existingListType: LibraryListType? = null,
    val isSelected: Boolean = !alreadyInLibrary
)

data class UnmatchedImportEntry(
    val entry: ParsedImportEntry,
    val reason: String? = null
)

sealed interface ImportResolveUpdate {
    data class Progress(
        val processed: Int,
        val total: Int,
        val matchedSoFar: Int,
        val currentTitle: String,
        val partialResolved: List<ResolvedImportItem> = emptyList(),
        val partialUnmatched: List<UnmatchedImportEntry> = emptyList()
    ) : ImportResolveUpdate

    data class Completed(
        val resolved: List<ResolvedImportItem>,
        val unmatched: List<UnmatchedImportEntry>,
        val cancelledEarly: Boolean = false
    ) : ImportResolveUpdate
}

data class ImportCommitProgress(
    val completed: Int,
    val total: Int,
    val phase: ImportCommitPhase
)

enum class ImportCommitPhase {
    SAVING_LIBRARY,
    SAVING_RATINGS
}

data class ImportCommitSummary(
    val addedToLibrary: Int,
    val updatedInLibrary: Int,
    val skippedExisting: Int,
    val ratingsSaved: Int,
    val failedCount: Int
)

fun LibraryListType.importPriority(): Int = when (this) {
    LibraryListType.FAVORITES -> 4
    LibraryListType.WATCHED -> 3
    LibraryListType.PLAN_TO_WATCH -> 2
    LibraryListType.DROPPED -> 1
}
