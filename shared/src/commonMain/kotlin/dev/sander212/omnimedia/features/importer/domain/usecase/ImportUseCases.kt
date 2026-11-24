package dev.sander212.omnimedia.features.importer.domain.usecase

import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitProgress
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitSummary
import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportResolveUpdate
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.model.ResolvedImportItem
import dev.sander212.omnimedia.features.importer.domain.repository.ImportRepository
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import kotlinx.coroutines.flow.Flow

class FetchAniListByUsernameUseCase(
    private val repository: ImportRepository
) {
    suspend operator fun invoke(username: String): Result<ParsedSourceBatch> =
        repository.fetchAniListByUsername(username)
}

class FetchLetterboxdByUsernameUseCase(
    private val repository: ImportRepository
) {
    suspend operator fun invoke(
        username: String,
        treatFiveStarsAsFavorite: Boolean = false
    ): Result<ParsedSourceBatch> =
        repository.fetchLetterboxdByUsername(username, treatFiveStarsAsFavorite)
}

class FetchShikimoriByUsernameUseCase(
    private val repository: ImportRepository
) {
    suspend operator fun invoke(username: String): Result<ParsedSourceBatch> =
        repository.fetchShikimoriByUsername(username)
}

class FetchMyAnimeListByUsernameUseCase(
    private val repository: ImportRepository
) {
    suspend operator fun invoke(username: String): Result<ParsedSourceBatch> =
        repository.fetchMyAnimeListByUsername(username)
}

class ParseImportFileUseCase(
    private val repository: ImportRepository
) {
    operator fun invoke(
        fileName: String,
        rawContent: String,
        sourceHint: ImportSource,
        defaultListType: LibraryListType,
        defaultMediaType: ImportMediaTypeHint,
        treatFiveStarsAsFavorite: Boolean
    ): ParsedSourceBatch = repository.parseImportedFile(
        fileName = fileName,
        rawContent = rawContent,
        sourceHint = sourceHint,
        defaultListType = defaultListType,
        defaultMediaType = defaultMediaType,
        treatFiveStarsAsFavorite = treatFiveStarsAsFavorite
    )
}

class ParsePastedListUseCase(
    private val repository: ImportRepository
) {
    operator fun invoke(
        rawText: String,
        defaultListType: LibraryListType,
        defaultMediaType: ImportMediaTypeHint
    ): ParsedSourceBatch = repository.parsePastedText(
        rawText = rawText,
        defaultListType = defaultListType,
        defaultMediaType = defaultMediaType
    )
}

class ResolveImportEntriesUseCase(
    private val repository: ImportRepository
) {
    operator fun invoke(entries: List<ParsedImportEntry>): Flow<ImportResolveUpdate> =
        repository.resolveEntriesAgainstTmdb(entries)
}

class CommitImportUseCase(
    private val repository: ImportRepository
) {
    suspend operator fun invoke(
        items: List<ResolvedImportItem>,
        overwriteExisting: Boolean,
        importRatings: Boolean,
        onProgress: (ImportCommitProgress) -> Unit = {}
    ): Result<ImportCommitSummary> = repository.commitImport(
        items = items,
        overwriteExisting = overwriteExisting,
        importRatings = importRatings,
        onProgress = onProgress
    )
}
