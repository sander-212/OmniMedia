package dev.sander212.omnimedia.features.importer.domain.repository

import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitProgress
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitSummary
import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportResolveUpdate
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.model.ResolvedImportItem
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import kotlinx.coroutines.flow.Flow

interface ImportRepository {
    suspend fun fetchAniListByUsername(username: String): Result<ParsedSourceBatch>

    suspend fun fetchLetterboxdByUsername(
        username: String,
        treatFiveStarsAsFavorite: Boolean = false
    ): Result<ParsedSourceBatch>

    suspend fun fetchShikimoriByUsername(username: String): Result<ParsedSourceBatch>

    suspend fun fetchMyAnimeListByUsername(username: String): Result<ParsedSourceBatch>

    fun parseImportedFile(
        fileName: String,
        rawContent: String,
        sourceHint: ImportSource,
        defaultListType: LibraryListType,
        defaultMediaType: ImportMediaTypeHint,
        treatFiveStarsAsFavorite: Boolean
    ): ParsedSourceBatch

    fun parsePastedText(
        rawText: String,
        defaultListType: LibraryListType,
        defaultMediaType: ImportMediaTypeHint
    ): ParsedSourceBatch

    fun resolveEntriesAgainstTmdb(
        entries: List<ParsedImportEntry>
    ): Flow<ImportResolveUpdate>

    suspend fun commitImport(
        items: List<ResolvedImportItem>,
        overwriteExisting: Boolean,
        importRatings: Boolean,
        onProgress: (ImportCommitProgress) -> Unit = {}
    ): Result<ImportCommitSummary>
}
