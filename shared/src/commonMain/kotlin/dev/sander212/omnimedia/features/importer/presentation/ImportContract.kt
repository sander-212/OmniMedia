package dev.sander212.omnimedia.features.importer.presentation

import dev.sander212.omnimedia.features.importer.data.remote.ImportErrorCode
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitPhase
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitSummary
import dev.sander212.omnimedia.features.importer.domain.model.ImportInputMode
import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ResolvedImportItem
import dev.sander212.omnimedia.features.importer.domain.model.UnmatchedImportEntry
import dev.sander212.omnimedia.features.library.presentation.LibraryListType

enum class ImportStage {
    SOURCE_SELECT,
    INPUT,
    RESOLVING,
    PREVIEW,
    IMPORTING,
    DONE
}

enum class ImportPreviewTab {
    MATCHED,
    UNMATCHED
}

enum class ImportUiError {
    NONE,
    EMPTY_INPUT,
    USER_NOT_FOUND,
    EMPTY_LIST,
    PRIVATE_OR_UNAVAILABLE,
    FILE_PARSE_EMPTY,
    FILE_TOO_LARGE,
    FILE_READ_FAILED,
    NO_MATCHES_FOUND,
    COMMIT_FAILED,
    NETWORK_ERROR
}

data class ImportState(
    val stage: ImportStage = ImportStage.SOURCE_SELECT,
    val selectedSource: ImportSource = ImportSource.ANILIST,
    val inputMode: ImportInputMode = ImportInputMode.USERNAME,
    val usernameInput: String = "",
    val pastedTextInput: String = "",
    val selectedFileName: String? = null,
    val defaultListType: LibraryListType = LibraryListType.WATCHED,
    val defaultMediaType: ImportMediaTypeHint = ImportMediaTypeHint.AUTO,
    val treatFiveStarsAsFavorite: Boolean = false,
    val isFetchingSource: Boolean = false,
    val sourceLabel: String = "",
    val totalDiscoveredCount: Int = 0,
    val wasTruncatedToCap: Boolean = false,
    val resolveProcessed: Int = 0,
    val resolveTotal: Int = 0,
    val resolveMatchedSoFar: Int = 0,
    val resolveCurrentTitle: String = "",
    val resolvedItems: List<ResolvedImportItem> = emptyList(),
    val unmatchedItems: List<UnmatchedImportEntry> = emptyList(),
    val previewTab: ImportPreviewTab = ImportPreviewTab.MATCHED,
    val overwriteExisting: Boolean = false,
    val importRatings: Boolean = false,
    val commitCompleted: Int = 0,
    val commitTotal: Int = 1,
    val commitPhase: ImportCommitPhase = ImportCommitPhase.SAVING_LIBRARY,
    val summary: ImportCommitSummary? = null,
    val error: ImportUiError = ImportUiError.NONE,
    val errorDetail: String? = null
) {
    val selectedCount: Int
        get() = resolvedItems.count { it.isSelected && (!it.alreadyInLibrary || overwriteExisting) }

    val existingInLibraryCount: Int
        get() = resolvedItems.count { it.alreadyInLibrary }

    val ratedSelectedCount: Int
        get() = resolvedItems.count {
            it.isSelected &&
                (!it.alreadyInLibrary || overwriteExisting) &&
                it.userRating != null &&
                it.userRating in 1..10
        }

    val totalRatedCount: Int
        get() = resolvedItems.count { it.userRating != null && it.userRating in 1..10 }
}

sealed interface ImportEvent {
    data class OnSelectSource(val source: ImportSource) : ImportEvent
    data class OnSelectInputMode(val mode: ImportInputMode) : ImportEvent
    data class OnUsernameChanged(val value: String) : ImportEvent
    data class OnPastedTextChanged(val value: String) : ImportEvent
    data class OnDefaultListChanged(val listType: LibraryListType) : ImportEvent
    data class OnDefaultMediaTypeChanged(val mediaType: ImportMediaTypeHint) : ImportEvent
    data class OnTreatFiveStarsChanged(val enabled: Boolean) : ImportEvent
    data object OnFetchByUsername : ImportEvent
    data class OnFilePicked(val fileName: String, val bytes: ByteArray) : ImportEvent
    data class OnFilePickFailed(val error: ImportUiError, val detail: String? = null) : ImportEvent
    data object OnSubmitPastedList : ImportEvent
    data object OnStopResolving : ImportEvent
    data class OnPreviewTabSelected(val tab: ImportPreviewTab) : ImportEvent
    data class OnToggleItemSelection(val itemId: String) : ImportEvent
    data class OnCycleItemTargetList(val itemId: String) : ImportEvent
    data object OnSelectAllNew : ImportEvent
    data object OnDeselectAll : ImportEvent
    data class OnOverwriteExistingChanged(val enabled: Boolean) : ImportEvent
    data class OnImportRatingsChanged(val enabled: Boolean) : ImportEvent
    data object OnConfirmImport : ImportEvent
    data object OnBackToSources : ImportEvent
    data object OnBackToInput : ImportEvent
    data object OnDismissError : ImportEvent
}

fun ImportErrorCode.toUiError(): ImportUiError = when (this) {
    ImportErrorCode.USER_NOT_FOUND -> ImportUiError.USER_NOT_FOUND
    ImportErrorCode.EMPTY_LIST -> ImportUiError.EMPTY_LIST
    ImportErrorCode.PRIVATE_OR_UNAVAILABLE -> ImportUiError.PRIVATE_OR_UNAVAILABLE
    ImportErrorCode.NETWORK_ERROR -> ImportUiError.NETWORK_ERROR
}
