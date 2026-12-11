package dev.sander212.omnimedia.features.importer.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.importer.data.remote.ImportSourceException
import dev.sander212.omnimedia.features.importer.domain.model.ImportInputMode
import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportResolveUpdate
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.model.ResolvedImportItem
import dev.sander212.omnimedia.features.importer.domain.model.UnmatchedImportEntry
import dev.sander212.omnimedia.features.importer.domain.usecase.CommitImportUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchAniListByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchLetterboxdByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchMyAnimeListByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.FetchShikimoriByUsernameUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.ParseImportFileUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.ParsePastedListUseCase
import dev.sander212.omnimedia.features.importer.domain.usecase.ResolveImportEntriesUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ImportScreenModel(
    private val fetchAniListByUsernameUseCase: FetchAniListByUsernameUseCase,
    private val fetchLetterboxdByUsernameUseCase: FetchLetterboxdByUsernameUseCase,
    private val fetchShikimoriByUsernameUseCase: FetchShikimoriByUsernameUseCase,
    private val fetchMyAnimeListByUsernameUseCase: FetchMyAnimeListByUsernameUseCase,
    private val parseImportFileUseCase: ParseImportFileUseCase,
    private val parsePastedListUseCase: ParsePastedListUseCase,
    private val resolveImportEntriesUseCase: ResolveImportEntriesUseCase,
    private val commitImportUseCase: CommitImportUseCase
) : StateScreenModel<ImportState>(ImportState()) {

    private var fetchJob: Job? = null
    private var resolveJob: Job? = null
    private var latestPartialResolved: List<ResolvedImportItem> = emptyList()
    private var latestPartialUnmatched: List<UnmatchedImportEntry> = emptyList()
    private var preferredDefaultListType: LibraryListType = LibraryListType.WATCHED

    fun setPreferredDefaultList(listType: LibraryListType) {
        preferredDefaultListType = listType
        mutableState.update { it.copy(defaultListType = listType) }
    }

    fun onEvent(event: ImportEvent) {
        when (event) {
            is ImportEvent.OnSelectSource -> selectSource(event.source)
            is ImportEvent.OnSelectInputMode -> {
                fetchJob?.cancel()
                mutableState.update {
                    it.copy(
                        inputMode = event.mode,
                        isFetchingSource = false,
                        error = ImportUiError.NONE,
                        errorDetail = null
                    )
                }
            }
            is ImportEvent.OnUsernameChanged -> {
                mutableState.update {
                    it.copy(
                        usernameInput = event.value,
                        error = ImportUiError.NONE,
                        errorDetail = null
                    )
                }
            }
            is ImportEvent.OnPastedTextChanged -> {
                mutableState.update {
                    it.copy(
                        pastedTextInput = event.value,
                        error = ImportUiError.NONE,
                        errorDetail = null
                    )
                }
            }
            is ImportEvent.OnDefaultListChanged -> {
                mutableState.update { it.copy(defaultListType = event.listType) }
            }
            is ImportEvent.OnDefaultMediaTypeChanged -> {
                mutableState.update { it.copy(defaultMediaType = event.mediaType) }
            }
            is ImportEvent.OnTreatFiveStarsChanged -> {
                mutableState.update { it.copy(treatFiveStarsAsFavorite = event.enabled) }
            }
            ImportEvent.OnFetchByUsername -> fetchByUsername()
            is ImportEvent.OnFilePicked -> handlePickedFile(event.fileName, event.bytes)
            is ImportEvent.OnFilePickFailed -> {
                mutableState.update {
                    it.copy(
                        error = event.error,
                        errorDetail = event.detail
                    )
                }
            }
            ImportEvent.OnSubmitPastedList -> handlePastedText()
            ImportEvent.OnStopResolving -> stopResolvingEarly()
            is ImportEvent.OnPreviewTabSelected -> {
                mutableState.update { it.copy(previewTab = event.tab) }
            }
            is ImportEvent.OnToggleItemSelection -> toggleItemSelection(event.itemId)
            is ImportEvent.OnCycleItemTargetList -> cycleItemTargetList(event.itemId)
            ImportEvent.OnSelectAllNew -> selectAllApplicable()
            ImportEvent.OnDeselectAll -> {
                mutableState.update { st ->
                    st.copy(resolvedItems = st.resolvedItems.map { it.copy(isSelected = false) })
                }
            }
            is ImportEvent.OnOverwriteExistingChanged -> {
                mutableState.update { st ->
                    val updatedItems = st.resolvedItems.map { item ->
                        if (item.alreadyInLibrary) {
                            item.copy(isSelected = event.enabled)
                        } else {
                            item
                        }
                    }
                    st.copy(
                        overwriteExisting = event.enabled,
                        resolvedItems = updatedItems
                    )
                }
            }
            is ImportEvent.OnImportRatingsChanged -> {
                mutableState.update { it.copy(importRatings = event.enabled) }
            }
            ImportEvent.OnConfirmImport -> confirmImport()
            ImportEvent.OnBackToSources -> {
                fetchJob?.cancel()
                resolveJob?.cancel()
                mutableState.update {
                    ImportState(stage = ImportStage.SOURCE_SELECT)
                }
            }
            ImportEvent.OnBackToInput -> {
                fetchJob?.cancel()
                resolveJob?.cancel()
                mutableState.update {
                    it.copy(
                        stage = ImportStage.INPUT,
                        isFetchingSource = false,
                        error = ImportUiError.NONE,
                        errorDetail = null
                    )
                }
            }
            ImportEvent.OnDismissError -> {
                mutableState.update { it.copy(error = ImportUiError.NONE, errorDetail = null) }
            }
        }
    }

    private fun selectSource(source: ImportSource) {
        fetchJob?.cancel()
        val defaultMode = when (source) {
            ImportSource.ANILIST -> ImportInputMode.USERNAME
            ImportSource.LETTERBOXD -> ImportInputMode.FILE
            ImportSource.SHIKIMORI -> ImportInputMode.USERNAME
            ImportSource.MYANIMELIST -> ImportInputMode.USERNAME
            ImportSource.IMDB_FILE -> ImportInputMode.FILE
            ImportSource.PASTE_LIST -> ImportInputMode.PASTE_TEXT
        }
        val defaultMedia = when (source) {
            ImportSource.ANILIST, ImportSource.SHIKIMORI, ImportSource.MYANIMELIST -> ImportMediaTypeHint.ANIME_SERIES
            ImportSource.LETTERBOXD -> ImportMediaTypeHint.MOVIE
            ImportSource.IMDB_FILE, ImportSource.PASTE_LIST -> ImportMediaTypeHint.AUTO
        }
        mutableState.update {
            it.copy(
                stage = ImportStage.INPUT,
                selectedSource = source,
                inputMode = defaultMode,
                defaultMediaType = defaultMedia,
                defaultListType = preferredDefaultListType,
                usernameInput = "",
                pastedTextInput = "",
                selectedFileName = null,
                error = ImportUiError.NONE,
                errorDetail = null
            )
        }
    }

    private fun fetchByUsername() {
        val current = state.value
        val trimmed = current.usernameInput.trim()
        if (trimmed.isBlank()) {
            mutableState.update { it.copy(error = ImportUiError.EMPTY_INPUT) }
            return
        }
        if (current.isFetchingSource) return

        mutableState.update {
            it.copy(
                isFetchingSource = true,
                error = ImportUiError.NONE,
                errorDetail = null
            )
        }

        fetchJob?.cancel()
        fetchJob = screenModelScope.launch {
            val result = when (current.selectedSource) {
                ImportSource.ANILIST -> fetchAniListByUsernameUseCase(trimmed)
                ImportSource.LETTERBOXD -> fetchLetterboxdByUsernameUseCase(
                    username = trimmed,
                    treatFiveStarsAsFavorite = current.treatFiveStarsAsFavorite
                )
                ImportSource.SHIKIMORI -> fetchShikimoriByUsernameUseCase(trimmed)
                ImportSource.MYANIMELIST -> fetchMyAnimeListByUsernameUseCase(trimmed)
                else -> Result.failure(IllegalStateException("Unsupported username source"))
            }

            result.onSuccess { batch ->
                mutableState.update { it.copy(isFetchingSource = false) }
                startResolving(batch)
            }.onFailure { throwable ->
                if (throwable is CancellationException) throw throwable
                val uiErr = when (throwable) {
                    is ImportSourceException -> throwable.code.toUiError()
                    else -> ImportUiError.NETWORK_ERROR
                }
                mutableState.update {
                    it.copy(
                        isFetchingSource = false,
                        error = uiErr,
                        errorDetail = throwable.message
                    )
                }
            }
        }
    }

    private fun handlePickedFile(fileName: String, bytes: ByteArray) {
        val current = state.value
        mutableState.update {
            it.copy(
                selectedFileName = fileName,
                isFetchingSource = true,
                error = ImportUiError.NONE,
                errorDetail = null
            )
        }
        fetchJob?.cancel()
        fetchJob = screenModelScope.launch {
            val batch = withContext(Dispatchers.Default) {
                val text = runCatching { bytes.decodeToString() }.getOrElse { "" }
                parseImportFileUseCase(
                    fileName = fileName,
                    rawContent = text,
                    sourceHint = current.selectedSource,
                    defaultListType = current.defaultListType,
                    defaultMediaType = current.defaultMediaType,
                    treatFiveStarsAsFavorite = current.treatFiveStarsAsFavorite
                )
            }
            mutableState.update { it.copy(isFetchingSource = false) }
            if (batch.entries.isEmpty()) {
                mutableState.update {
                    it.copy(
                        error = ImportUiError.FILE_PARSE_EMPTY,
                        errorDetail = fileName
                    )
                }
                return@launch
            }
            startResolving(batch)
        }
    }

    private fun handlePastedText() {
        val current = state.value
        if (current.pastedTextInput.isBlank()) {
            mutableState.update { it.copy(error = ImportUiError.EMPTY_INPUT) }
            return
        }

        mutableState.update {
            it.copy(
                isFetchingSource = true,
                error = ImportUiError.NONE,
                errorDetail = null
            )
        }
        fetchJob?.cancel()
        fetchJob = screenModelScope.launch {
            val batch = withContext(Dispatchers.Default) {
                parsePastedListUseCase(
                    rawText = current.pastedTextInput,
                    defaultListType = current.defaultListType,
                    defaultMediaType = current.defaultMediaType
                )
            }
            mutableState.update { it.copy(isFetchingSource = false) }
            if (batch.entries.isEmpty()) {
                mutableState.update { it.copy(error = ImportUiError.FILE_PARSE_EMPTY) }
                return@launch
            }
            startResolving(batch)
        }
    }

    private fun startResolving(batch: ParsedSourceBatch) {
        resolveJob?.cancel()
        latestPartialResolved = emptyList()
        latestPartialUnmatched = emptyList()

        mutableState.update {
            it.copy(
                stage = ImportStage.RESOLVING,
                sourceLabel = batch.sourceLabel,
                totalDiscoveredCount = batch.totalDiscoveredCount,
                wasTruncatedToCap = batch.wasTruncatedToCap,
                resolveProcessed = 0,
                resolveTotal = batch.entries.size,
                resolveMatchedSoFar = 0,
                resolveCurrentTitle = batch.entries.firstOrNull()?.title.orEmpty(),
                resolvedItems = emptyList(),
                unmatchedItems = emptyList(),
                previewTab = ImportPreviewTab.MATCHED,
                overwriteExisting = false,
                importRatings = false,
                error = ImportUiError.NONE,
                errorDetail = null
            )
        }

        resolveJob = screenModelScope.launch {
            try {
                resolveImportEntriesUseCase(batch.entries).collect { update ->
                    when (update) {
                        is ImportResolveUpdate.Progress -> {
                            if (update.partialResolved.isNotEmpty() || update.partialUnmatched.isNotEmpty()) {
                                latestPartialResolved = update.partialResolved
                                latestPartialUnmatched = update.partialUnmatched
                            }
                            mutableState.update {
                                it.copy(
                                    resolveProcessed = update.processed,
                                    resolveTotal = update.total,
                                    resolveMatchedSoFar = update.matchedSoFar,
                                    resolveCurrentTitle = update.currentTitle
                                )
                            }
                        }

                        is ImportResolveUpdate.Completed -> {
                            finishResolving(update.resolved, update.unmatched)
                        }
                    }
                }
            } catch (_: CancellationException) {
                // Handled intentionally by stopResolvingEarly or navigation.
            } catch (e: Exception) {
                if (latestPartialResolved.isNotEmpty()) {
                    finishResolving(latestPartialResolved, latestPartialUnmatched)
                } else {
                    mutableState.update {
                        it.copy(
                            stage = ImportStage.INPUT,
                            error = ImportUiError.NETWORK_ERROR,
                            errorDetail = e.message
                        )
                    }
                }
            }
        }
    }

    private fun stopResolvingEarly() {
        resolveJob?.cancel()
        if (latestPartialResolved.isNotEmpty()) {
            finishResolving(latestPartialResolved, latestPartialUnmatched)
        } else {
            mutableState.update {
                it.copy(
                    stage = ImportStage.INPUT,
                    error = ImportUiError.NONE,
                    errorDetail = null
                )
            }
        }
    }

    private fun finishResolving(
        resolved: List<ResolvedImportItem>,
        unmatched: List<UnmatchedImportEntry>
    ) {
        if (resolved.isEmpty()) {
            mutableState.update {
                it.copy(
                    stage = ImportStage.INPUT,
                    unmatchedItems = unmatched,
                    error = ImportUiError.NO_MATCHES_FOUND
                )
            }
            return
        }

        val ratedNewCount = resolved.count { !it.alreadyInLibrary && it.userRating != null }
        // Auto-enable rating sync for reasonably sized lists; let users opt in explicitly for huge rated lists.
        val defaultImportRatings = ratedNewCount in 1..40

        mutableState.update {
            it.copy(
                stage = ImportStage.PREVIEW,
                resolvedItems = resolved,
                unmatchedItems = unmatched,
                previewTab = ImportPreviewTab.MATCHED,
                importRatings = defaultImportRatings,
                error = ImportUiError.NONE
            )
        }
    }

    private fun toggleItemSelection(itemId: String) {
        mutableState.update { st ->
            val target = st.resolvedItems.firstOrNull { it.id == itemId } ?: return@update st
            val nextSelected = !target.isSelected
            val nextOverwrite = if (target.alreadyInLibrary && nextSelected) true else st.overwriteExisting
            st.copy(
                overwriteExisting = nextOverwrite,
                resolvedItems = st.resolvedItems.map { item ->
                    if (item.id == itemId) item.copy(isSelected = nextSelected) else item
                }
            )
        }
    }

    private fun cycleItemTargetList(itemId: String) {
        val cycleOrder = listOf(
            LibraryListType.WATCHED,
            LibraryListType.PLAN_TO_WATCH,
            LibraryListType.FAVORITES,
            LibraryListType.DROPPED
        )
        mutableState.update { st ->
            st.copy(
                resolvedItems = st.resolvedItems.map { item ->
                    if (item.id != itemId) {
                        item
                    } else {
                        val idx = cycleOrder.indexOf(item.targetList)
                        val next = cycleOrder[(idx + 1) % cycleOrder.size]
                        item.copy(targetList = next)
                    }
                }
            )
        }
    }

    private fun selectAllApplicable() {
        mutableState.update { st ->
            st.copy(
                resolvedItems = st.resolvedItems.map { item ->
                    val shouldSelect = !item.alreadyInLibrary || st.overwriteExisting
                    item.copy(isSelected = shouldSelect)
                }
            )
        }
    }

    private fun confirmImport() {
        val current = state.value
        if (current.selectedCount == 0) return

        mutableState.update {
            it.copy(
                stage = ImportStage.IMPORTING,
                commitCompleted = 0,
                commitTotal = maxOf(1, current.selectedCount),
                error = ImportUiError.NONE,
                errorDetail = null
            )
        }

        screenModelScope.launch {
            val result = commitImportUseCase(
                items = current.resolvedItems,
                overwriteExisting = current.overwriteExisting,
                importRatings = current.importRatings,
                onProgress = { progress ->
                    mutableState.update {
                        it.copy(
                            commitCompleted = progress.completed,
                            commitTotal = progress.total,
                            commitPhase = progress.phase
                        )
                    }
                }
            )

            result.onSuccess { summary ->
                mutableState.update {
                    it.copy(
                        stage = ImportStage.DONE,
                        summary = summary
                    )
                }
            }.onFailure { err ->
                mutableState.update {
                    it.copy(
                        stage = ImportStage.PREVIEW,
                        error = ImportUiError.COMMIT_FAILED,
                        errorDetail = err.message
                    )
                }
            }
        }
    }

    override fun onDispose() {
        fetchJob?.cancel()
        resolveJob?.cancel()
        super.onDispose()
    }
}
