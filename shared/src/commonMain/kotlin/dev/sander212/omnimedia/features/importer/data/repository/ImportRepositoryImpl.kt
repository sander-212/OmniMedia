package dev.sander212.omnimedia.features.importer.data.repository

import dev.sander212.omnimedia.features.importer.data.remote.AniListApiClient
import dev.sander212.omnimedia.features.importer.data.remote.LetterboxdRssClient
import dev.sander212.omnimedia.features.importer.data.remote.MalListApiClient
import dev.sander212.omnimedia.features.importer.data.remote.ShikimoriApiClient
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitPhase
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitProgress
import dev.sander212.omnimedia.features.importer.domain.model.ImportCommitSummary
import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportResolveUpdate
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.model.ResolvedImportItem
import dev.sander212.omnimedia.features.importer.domain.model.UnmatchedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.importPriority
import dev.sander212.omnimedia.features.importer.domain.parser.ExternalListParsers
import dev.sander212.omnimedia.features.importer.domain.repository.ImportRepository
import dev.sander212.omnimedia.features.library.domain.model.LibraryItem
import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponse
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponseDto
import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.round

@Serializable
private data class TmdbFindResponseDto(
    @SerialName("movie_results") val movieResults: List<MediaListResponseDto> = emptyList(),
    @SerialName("tv_results") val tvResults: List<MediaListResponseDto> = emptyList()
)

@Serializable
private data class TmdbMultiItemDto(
    val id: Int,
    @SerialName("media_type") val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    @SerialName("original_title") val originalTitle: String? = null,
    @SerialName("original_name") val originalName: String? = null,
    @SerialName("poster_path") val posterPath: String? = null,
    @SerialName("vote_average") val voteAverage: Double? = null,
    val popularity: Double? = null,
    @SerialName("original_language") val originalLanguage: String? = null,
    @SerialName("genre_ids") val genreIds: List<Int>? = null,
    @SerialName("release_date") val releaseDate: String? = null,
    @SerialName("first_air_date") val firstAirDate: String? = null
)

@Serializable
private data class TmdbMultiSearchResponseDto(
    val results: List<TmdbMultiItemDto> = emptyList()
)

private data class MatchedMedia(
    val preview: MediaPreview,
    val releaseYear: String
)

private class ImportNetworkFailureException(cause: Throwable) :
    Exception(cause.message ?: "Network error", cause)

class ImportRepositoryImpl(
    private val tmdbHttpClient: HttpClient,
    private val aniListApiClient: AniListApiClient,
    private val letterboxdRssClient: LetterboxdRssClient,
    private val shikimoriApiClient: ShikimoriApiClient,
    private val malListApiClient: MalListApiClient,
    private val libraryRepository: LibraryRepository,
    private val reviewRepository: ReviewRepository
) : ImportRepository {

    companion object {
        private const val POSTER_BASE = "https://image.tmdb.org/t/p/w500"
        private const val RESOLVE_CHUNK_SIZE = 4
        private const val CHUNK_PACING_MS = 95L
        private const val RATING_CHUNK_SIZE = 3
        private const val MIN_MATCH_SCORE = 48.0
        private const val MIN_ANTHOLOGY_FALLBACK_SCORE = 64.0
    }

    override suspend fun fetchAniListByUsername(username: String): Result<ParsedSourceBatch> =
        try {
            Result.success(aniListApiClient.fetchUserAnimeList(username))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override suspend fun fetchLetterboxdByUsername(
        username: String,
        treatFiveStarsAsFavorite: Boolean
    ): Result<ParsedSourceBatch> =
        try {
            Result.success(letterboxdRssClient.fetchUserRss(username, treatFiveStarsAsFavorite))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override suspend fun fetchShikimoriByUsername(username: String): Result<ParsedSourceBatch> =
        try {
            Result.success(shikimoriApiClient.fetchUserAnimeList(username))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override suspend fun fetchMyAnimeListByUsername(username: String): Result<ParsedSourceBatch> =
        try {
            Result.success(malListApiClient.fetchUserAnimeList(username))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }

    override fun parseImportedFile(
        fileName: String,
        rawContent: String,
        sourceHint: ImportSource,
        defaultListType: LibraryListType,
        defaultMediaType: ImportMediaTypeHint,
        treatFiveStarsAsFavorite: Boolean
    ): ParsedSourceBatch = ExternalListParsers.parseImportedFile(
        fileName = fileName,
        rawContent = rawContent,
        sourceHint = sourceHint,
        defaultListType = defaultListType,
        defaultMediaType = defaultMediaType,
        treatFiveStarsAsFavorite = treatFiveStarsAsFavorite
    )

    override fun parsePastedText(
        rawText: String,
        defaultListType: LibraryListType,
        defaultMediaType: ImportMediaTypeHint
    ): ParsedSourceBatch = ExternalListParsers.finalizeBatch(
        source = ImportSource.PASTE_LIST,
        sourceLabel = "",
        rawEntries = ExternalListParsers.parsePlainTextList(
            rawText = rawText,
            defaultListType = defaultListType,
            defaultMediaType = defaultMediaType
        )
    )

    override fun resolveEntriesAgainstTmdb(
        entries: List<ParsedImportEntry>
    ): Flow<ImportResolveUpdate> = flow {
        if (entries.isEmpty()) {
            emit(ImportResolveUpdate.Completed(emptyList(), emptyList()))
            return@flow
        }

        val existingLibrary = libraryRepository.getLibraryItemsSnapshot()
        val existingByKey = existingLibrary.associateBy { it.canonicalKey }

        val resolvedByKey = linkedMapOf<String, ResolvedImportItem>()
        val unmatched = mutableListOf<UnmatchedImportEntry>()
        val lookupCache = mutableMapOf<String, MatchedMedia?>()
        var processed = 0
        val total = entries.size

        emit(
            ImportResolveUpdate.Progress(
                processed = 0,
                total = total,
                matchedSoFar = 0,
                currentTitle = entries.first().title
            )
        )

        val chunks = entries.chunked(RESOLVE_CHUNK_SIZE)
        var consecutiveNetworkErrorChunks = 0
        for ((chunkIdx, chunk) in chunks.withIndex()) {
            data class ChunkEntryResult(
                val entry: ParsedImportEntry,
                val cacheKey: String,
                val matched: MatchedMedia?,
                val networkError: ImportNetworkFailureException?
            )
            val chunkResults = coroutineScope {
                chunk.map { entry ->
                    async {
                        val cacheKey = buildLookupCacheKey(entry)
                        if (lookupCache.containsKey(cacheKey)) {
                            ChunkEntryResult(entry, cacheKey, lookupCache[cacheKey], null)
                        } else {
                            try {
                                ChunkEntryResult(entry, cacheKey, resolveSingleEntry(entry, existingByKey), null)
                            } catch (netErr: ImportNetworkFailureException) {
                                ChunkEntryResult(entry, cacheKey, null, netErr)
                            }
                        }
                    }
                }.awaitAll()
            }

            val networkErrors = chunkResults.mapNotNull { it.networkError }
            if (networkErrors.size == chunk.size && networkErrors.isNotEmpty()) {
                consecutiveNetworkErrorChunks++
                if (consecutiveNetworkErrorChunks >= 2 || chunkIdx == chunks.lastIndex) {
                    throw networkErrors.last()
                }
            } else {
                consecutiveNetworkErrorChunks = 0
            }

            for ((entry, cacheKey, matched, netErr) in chunkResults) {
                if (netErr == null) {
                    lookupCache[cacheKey] = matched
                }
                processed++
                if (matched == null) {
                    unmatched.add(UnmatchedImportEntry(entry = entry))
                } else {
                    val canonicalKey = matched.preview.canonicalKey
                    val existingLibItem = existingByKey[canonicalKey]
                    val alreadyInLibrary = existingLibItem != null
                    val candidate = ResolvedImportItem(
                        id = canonicalKey,
                        entry = entry,
                        media = matched.preview,
                        releaseYear = matched.releaseYear,
                        targetList = entry.targetList,
                        userRating = entry.userRating,
                        alreadyInLibrary = alreadyInLibrary,
                        existingListType = existingLibItem?.listType,
                        isSelected = !alreadyInLibrary
                    )
                    val prev = resolvedByKey[canonicalKey]
                    if (prev == null) {
                        resolvedByKey[canonicalKey] = candidate
                    } else {
                        // Multiple seasons/anthology chapters mapping to the same TMDb show merge cleanly.
                        val bestList = if (candidate.targetList.importPriority() > prev.targetList.importPriority()) {
                            candidate.targetList
                        } else {
                            prev.targetList
                        }
                        val bestRating = listOfNotNull(prev.userRating, candidate.userRating).maxOrNull()
                        resolvedByKey[canonicalKey] = prev.copy(
                            targetList = bestList,
                            userRating = bestRating
                        )
                    }
                }
            }

            val shouldEmitSnapshot = (chunkIdx % 4 == 0) || (chunkIdx == chunks.lastIndex)
            emit(
                ImportResolveUpdate.Progress(
                    processed = processed,
                    total = total,
                    matchedSoFar = resolvedByKey.size,
                    currentTitle = chunk.last().title,
                    partialResolved = if (shouldEmitSnapshot) resolvedByKey.values.toList() else emptyList(),
                    partialUnmatched = if (shouldEmitSnapshot) unmatched.toList() else emptyList()
                )
            )

            // Gentle pacing for larger lists (400..2000+ titles) to stay comfortably under TMDb limits.
            if (total > 16 && chunkIdx < chunks.lastIndex) {
                delay(CHUNK_PACING_MS)
            }
        }

        emit(
            ImportResolveUpdate.Completed(
                resolved = resolvedByKey.values.toList(),
                unmatched = unmatched
            )
        )
    }

    override suspend fun commitImport(
        items: List<ResolvedImportItem>,
        overwriteExisting: Boolean,
        importRatings: Boolean,
        onProgress: (ImportCommitProgress) -> Unit
    ): Result<ImportCommitSummary> {
        return try {
            val selected = items.filter { it.isSelected }
            val toSave = selected.filter { !it.alreadyInLibrary || overwriteExisting }
            val skippedExisting = items.count { it.alreadyInLibrary && (!it.isSelected || !overwriteExisting) }

            val newlyAdded = toSave.count { !it.alreadyInLibrary }
            val updatedExisting = toSave.count { it.alreadyInLibrary }

            val ratingsToSave = if (importRatings) {
                selected.filter { it.userRating != null && it.userRating in 1..10 }
            } else {
                emptyList()
            }

            val totalSteps = maxOf(1, toSave.size + ratingsToSave.size)
            onProgress(
                ImportCommitProgress(
                    completed = 0,
                    total = totalSteps,
                    phase = ImportCommitPhase.SAVING_LIBRARY
                )
            )

            if (toSave.isNotEmpty()) {
                val batchResult = libraryRepository.addMediaBatchToList(
                    toSave.map { it.media to it.targetList }
                )
                if (batchResult.isFailure) {
                    return Result.failure(batchResult.exceptionOrNull() ?: Exception("Failed to write library batch"))
                }
            }

            var completedOps = toSave.size
            onProgress(
                ImportCommitProgress(
                    completed = completedOps,
                    total = totalSteps,
                    phase = if (ratingsToSave.isNotEmpty()) ImportCommitPhase.SAVING_RATINGS else ImportCommitPhase.SAVING_LIBRARY
                )
            )

            var ratingsSaved = 0
            var failedRatings = 0
            if (ratingsToSave.isNotEmpty()) {
                ratingsToSave.chunked(RATING_CHUNK_SIZE).forEach { chunk ->
                    val results = coroutineScope {
                        chunk.map { item ->
                            async {
                                reviewRepository.submitRatingOrReview(
                                    mediaPreview = item.media,
                                    releaseYear = item.releaseYear,
                                    rating = item.userRating ?: return@async Result.failure(IllegalArgumentException()),
                                    text = null,
                                    containsSpoilers = null
                                )
                            }
                        }.awaitAll()
                    }
                    results.forEach { res ->
                        if (res.isSuccess) ratingsSaved++ else failedRatings++
                    }
                    completedOps += chunk.size
                    onProgress(
                        ImportCommitProgress(
                            completed = completedOps,
                            total = totalSteps,
                            phase = ImportCommitPhase.SAVING_RATINGS
                        )
                    )
                }
            }

            Result.success(
                ImportCommitSummary(
                    addedToLibrary = newlyAdded,
                    updatedInLibrary = updatedExisting,
                    skippedExisting = skippedExisting,
                    ratingsSaved = ratingsSaved,
                    failedCount = failedRatings
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildLookupCacheKey(entry: ParsedImportEntry): String {
        return when {
            entry.tmdbId != null -> "tmdb:${entry.mediaTypeHint.name}:${entry.tmdbId}"
            entry.imdbId != null -> "imdb:${entry.imdbId}"
            else -> "q:${entry.mediaTypeHint.name}:${ExternalListParsers.normalizeTitleForMatching(entry.title)}:${entry.year ?: 0}"
        }
    }

    private suspend fun tmdbGetSafe(
        endpoint: String,
        block: HttpRequestBuilder.() -> Unit = {}
    ): HttpResponse {
        try {
            var response = tmdbHttpClient.get(endpoint, block)
            var attempt = 0
            while (response.status == HttpStatusCode.TooManyRequests && attempt < 2) {
                attempt++
                val fallbackWait = if (attempt == 1) 2L else 4L
                val retryAfterSeconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull() ?: fallbackWait
                delay(retryAfterSeconds.coerceIn(1L, 8L) * 1_000L)
                response = tmdbHttpClient.get(endpoint, block)
            }
            return response
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw ImportNetworkFailureException(e)
        }
    }

    private suspend fun resolveSingleEntry(
        entry: ParsedImportEntry,
        existingByKey: Map<String, LibraryItem>
    ): MatchedMedia? {
        // Fast-path 0: Already in library with known TMDb ID and unambiguous Movie/TV type -> zero network calls!
        val expectedIsMovie: Boolean? = when (entry.mediaTypeHint) {
            ImportMediaTypeHint.MOVIE, ImportMediaTypeHint.ANIME_MOVIE -> true
            ImportMediaTypeHint.SERIES, ImportMediaTypeHint.ANIME_SERIES -> false
            ImportMediaTypeHint.AUTO -> null
        }
        if (entry.tmdbId != null && expectedIsMovie != null) {
            val existingKey = MediaKey.canonical(entry.tmdbId, expectedIsMovie)
            existingByKey[existingKey]?.let { existing ->
                val mediaType = runCatching { MediaType.valueOf(existing.mediaType) }.getOrDefault(MediaType.MOVIE)
                return MatchedMedia(
                    preview = MediaPreview(
                        id = existing.mediaId,
                        title = existing.title,
                        posterUrl = existing.posterUrl,
                        rating = existing.rating,
                        isMovie = existing.resolvedIsMovie,
                        mediaType = mediaType
                    ),
                    releaseYear = entry.year?.toString().orEmpty()
                )
            }
        }

        // Fast-path 1: Exact TMDb ID lookup (e.g. Letterboxd RSS / Simkl / Trakt).
        entry.tmdbId?.let { id ->
            val direct = fetchByTmdbId(id, entry.mediaTypeHint)
            if (direct != null) return direct
        }

        // Fast-path 2: Exact IMDb ID lookup via TMDb /find/{imdb_id} (100% accuracy for IMDb CSVs!).
        entry.imdbId?.let { imdbId ->
            val found = fetchByImdbId(imdbId, entry.mediaTypeHint)
            if (found != null) return found
        }

        // Strategy 3: Smart title + year search with Movie <-> TV fallback & anthology subtitle resolution.
        return searchByTitleAndYear(entry)
    }

    private suspend fun fetchByTmdbId(
        tmdbId: Int,
        hint: ImportMediaTypeHint
    ): MatchedMedia? {
        val preferTv = hint == ImportMediaTypeHint.SERIES || hint == ImportMediaTypeHint.ANIME_SERIES
        val primaryEndpoint = if (preferTv) "tv/$tmdbId" else "movie/$tmdbId"
        val fallbackEndpoint = if (preferTv) "movie/$tmdbId" else "tv/$tmdbId"

        fetchTmdbDetailAsPreview(primaryEndpoint, isMovie = !preferTv, hint = hint)?.let { return it }
        if (hint == ImportMediaTypeHint.AUTO || hint == ImportMediaTypeHint.MOVIE) {
            return fetchTmdbDetailAsPreview(fallbackEndpoint, isMovie = preferTv, hint = hint)
        }
        return null
    }

    private suspend fun fetchTmdbDetailAsPreview(
        endpoint: String,
        isMovie: Boolean,
        hint: ImportMediaTypeHint
    ): MatchedMedia? {
        return try {
            val response = tmdbGetSafe(endpoint)
            if (response.status.value !in 200..299) return null
            val dto = response.body<MediaDetailDto>()
            val displayTitle = dto.title ?: dto.name ?: return null
            val formattedRating = dto.voteAverage?.let { (round(it * 10) / 10).toString() } ?: "0.0"
            val mediaType = when {
                hint == ImportMediaTypeHint.ANIME_SERIES || hint == ImportMediaTypeHint.ANIME_MOVIE -> MediaType.ANIME
                isMovie -> MediaType.MOVIE
                else -> MediaType.SERIAL
            }
            val releaseYear = (dto.releaseDate ?: dto.firstAirDate)?.substringBefore("-").orEmpty()
            MatchedMedia(
                preview = MediaPreview(
                    id = dto.id,
                    title = displayTitle,
                    posterUrl = dto.posterPath?.let { "$POSTER_BASE$it" }.orEmpty(),
                    rating = formattedRating,
                    isMovie = isMovie,
                    mediaType = mediaType
                ),
                releaseYear = releaseYear
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: ImportNetworkFailureException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun fetchByImdbId(
        imdbId: String,
        hint: ImportMediaTypeHint
    ): MatchedMedia? {
        return try {
            val response = tmdbGetSafe("find/$imdbId") {
                parameter("external_source", "imdb_id")
            }
            if (response.status.value !in 200..299) return null
            val body = response.body<TmdbFindResponseDto>()

            val movie = body.movieResults.firstOrNull()
            val tv = body.tvResults.firstOrNull()
            val chosen = when (hint) {
                ImportMediaTypeHint.MOVIE, ImportMediaTypeHint.ANIME_MOVIE -> movie ?: tv
                ImportMediaTypeHint.SERIES, ImportMediaTypeHint.ANIME_SERIES -> tv ?: movie
                ImportMediaTypeHint.AUTO -> movie ?: tv
            } ?: return null

            dtoToMatchedMedia(chosen, isMovie = chosen === movie, hint = hint)
        } catch (e: CancellationException) {
            throw e
        } catch (e: ImportNetworkFailureException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun searchByTitleAndYear(entry: ParsedImportEntry): MatchedMedia? {
        val strippedPrimary = if (
            entry.mediaTypeHint == ImportMediaTypeHint.ANIME_SERIES ||
            entry.mediaTypeHint == ImportMediaTypeHint.ANIME_MOVIE
        ) {
            ExternalListParsers.stripAnimeSeasonSuffix(entry.title)
        } else {
            entry.title
        }

        val candidateQueries = buildList {
            add(entry.title)
            if (!strippedPrimary.equals(entry.title, ignoreCase = true)) {
                add(strippedPrimary)
            }
            entry.alternativeTitles.forEach { alt ->
                add(alt)
                if (entry.mediaTypeHint == ImportMediaTypeHint.ANIME_SERIES) {
                    val strippedAlt = ExternalListParsers.stripAnimeSeasonSuffix(alt)
                    if (!strippedAlt.equals(alt, ignoreCase = true)) add(strippedAlt)
                }
            }
        }.map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
            .take(3)

        val expectedNormalizedTitles = (candidateQueries + entry.alternativeTitles)
            .map { ExternalListParsers.normalizeTitleForMatching(it) }
            .filter { it.isNotBlank() }
            .distinct()

        val readableFallbackTitle = (listOf(entry.title) + entry.alternativeTitles)
            .firstOrNull { it.isNotBlank() && !it.containsUnreadableCjkScript() }

        var bestOverall: Pair<MatchedMedia, Double>? = null

        for ((idx, query) in candidateQueries.withIndex()) {
            val useYearParam = idx == 0 && entry.year != null &&
                entry.mediaTypeHint != ImportMediaTypeHint.ANIME_SERIES
            val candidates = queryTmdbForHint(query, entry.mediaTypeHint, if (useYearParam) entry.year else null)
            val scored = pickBestCandidate(
                candidates = candidates,
                expectedTitles = expectedNormalizedTitles,
                expectedYear = entry.year,
                hint = entry.mediaTypeHint,
                fallbackReadableTitle = readableFallbackTitle
            )
            if (scored != null && (bestOverall == null || scored.second > bestOverall.second)) {
                bestOverall = scored
            }
            if (bestOverall != null && bestOverall.second >= 115.0) {
                break
            }

            // If year-filtered query found nothing, retry same title without year constraint once.
            if (candidates.isEmpty() && useYearParam) {
                val relaxed = queryTmdbForHint(query, entry.mediaTypeHint, year = null)
                val relaxedScored = pickBestCandidate(
                    candidates = relaxed,
                    expectedTitles = expectedNormalizedTitles,
                    expectedYear = entry.year,
                    hint = entry.mediaTypeHint,
                    fallbackReadableTitle = readableFallbackTitle
                )
                if (relaxedScored != null && (bestOverall == null || relaxedScored.second > bestOverall.second)) {
                    bestOverall = relaxedScored
                }
                if (bestOverall != null && bestOverall.second >= 115.0) {
                    break
                }
            }
        }

        // Fallback 1: Opposite media type (handles Letterboxd limited TV series like DAHMER / Chernobyl / Monster,
        // or anime movies cataloged as TV specials and vice versa).
        if (bestOverall == null || bestOverall.second < MIN_MATCH_SCORE) {
            val fallbackHint = when (entry.mediaTypeHint) {
                ImportMediaTypeHint.MOVIE -> ImportMediaTypeHint.SERIES
                ImportMediaTypeHint.SERIES -> ImportMediaTypeHint.MOVIE
                ImportMediaTypeHint.ANIME_SERIES -> ImportMediaTypeHint.ANIME_MOVIE
                ImportMediaTypeHint.ANIME_MOVIE -> ImportMediaTypeHint.ANIME_SERIES
                ImportMediaTypeHint.AUTO -> null
            }
            if (fallbackHint != null) {
                val altCandidates = queryTmdbForHint(candidateQueries.first(), fallbackHint, year = null)
                val altScored = pickBestCandidate(
                    candidates = altCandidates,
                    expectedTitles = expectedNormalizedTitles,
                    expectedYear = entry.year,
                    hint = fallbackHint,
                    fallbackReadableTitle = readableFallbackTitle
                )
                if (altScored != null && (bestOverall == null || altScored.second > bestOverall.second)) {
                    bestOverall = altScored
                }
            }
        }

        // Fallback 2: Anthology / subtitled series (e.g. "Monster: The Ed Gein Story", "DAHMER - Monster: ...").
        if (bestOverall == null || bestOverall.second < MIN_MATCH_SCORE) {
            val anthologyQueries = ExternalListParsers.extractAnthologyFallbackQueries(entry.title).take(3)
            if (anthologyQueries.isNotEmpty()) {
                val anthologyHints = when (entry.mediaTypeHint) {
                    ImportMediaTypeHint.ANIME_SERIES, ImportMediaTypeHint.ANIME_MOVIE -> {
                        listOf(ImportMediaTypeHint.ANIME_SERIES, ImportMediaTypeHint.ANIME_MOVIE)
                    }
                    else -> listOf(ImportMediaTypeHint.SERIES, ImportMediaTypeHint.MOVIE)
                }

                var bestAnthology: Pair<MatchedMedia, Double>? = null
                for (subQuery in anthologyQueries) {
                    val subNormalized = listOf(ExternalListParsers.normalizeTitleForMatching(subQuery)) + expectedNormalizedTitles
                    for (hintToTry in anthologyHints) {
                        val subCandidates = queryTmdbForHint(subQuery, hintToTry, year = null)
                        val subScored = pickBestCandidate(
                            candidates = subCandidates,
                            expectedTitles = subNormalized,
                            expectedYear = entry.year,
                            hint = hintToTry,
                            fallbackReadableTitle = readableFallbackTitle
                        )
                        if (subScored != null && (bestAnthology == null || subScored.second > bestAnthology.second)) {
                            bestAnthology = subScored
                        }
                        if (bestAnthology != null && bestAnthology.second >= 120.0) break
                    }
                    if (bestAnthology != null && bestAnthology.second >= 120.0) break
                }

                if (bestAnthology != null && bestAnthology.second >= MIN_ANTHOLOGY_FALLBACK_SCORE) {
                    return bestAnthology.first
                }
            }
        }

        return bestOverall?.takeIf { it.second >= MIN_MATCH_SCORE }?.first
    }

    private data class CandidateSearchItem(
        val id: Int,
        val displayTitle: String,
        val altTitle: String?,
        val posterPath: String?,
        val voteAverage: Double?,
        val popularity: Double?,
        val originalLanguage: String?,
        val genreIds: List<Int>?,
        val releaseDate: String?,
        val isMovie: Boolean
    )

    private suspend fun queryTmdbForHint(
        query: String,
        hint: ImportMediaTypeHint,
        year: Int?
    ): List<CandidateSearchItem> {
        return try {
            when (hint) {
                ImportMediaTypeHint.MOVIE, ImportMediaTypeHint.ANIME_MOVIE -> {
                    val response = tmdbGetSafe("search/movie") {
                        parameter("query", query)
                        parameter("include_adult", "false")
                        year?.let { parameter("year", it.toString()) }
                    }
                    if (response.status.value !in 200..299) return emptyList()
                    val res = response.body<MediaListResponse>().results
                    res.mapNotNull { dto ->
                        val t = dto.title ?: dto.name ?: return@mapNotNull null
                        CandidateSearchItem(
                            id = dto.id,
                            displayTitle = t,
                            altTitle = dto.originalTitle ?: dto.originalName,
                            posterPath = dto.posterPath,
                            voteAverage = dto.voteAverage,
                            popularity = dto.popularity,
                            originalLanguage = dto.originalLanguage,
                            genreIds = dto.genreIds,
                            releaseDate = dto.releaseDate,
                            isMovie = true
                        )
                    }
                }

                ImportMediaTypeHint.SERIES, ImportMediaTypeHint.ANIME_SERIES -> {
                    val response = tmdbGetSafe("search/tv") {
                        parameter("query", query)
                        parameter("include_adult", "false")
                        year?.let { parameter("first_air_date_year", it.toString()) }
                    }
                    if (response.status.value !in 200..299) return emptyList()
                    val res = response.body<MediaListResponse>().results
                    res.mapNotNull { dto ->
                        val t = dto.name ?: dto.title ?: return@mapNotNull null
                        CandidateSearchItem(
                            id = dto.id,
                            displayTitle = t,
                            altTitle = dto.originalName ?: dto.originalTitle,
                            posterPath = dto.posterPath,
                            voteAverage = dto.voteAverage,
                            popularity = dto.popularity,
                            originalLanguage = dto.originalLanguage,
                            genreIds = dto.genreIds,
                            releaseDate = dto.firstAirDate,
                            isMovie = false
                        )
                    }
                }

                ImportMediaTypeHint.AUTO -> {
                    val response = tmdbGetSafe("search/multi") {
                        parameter("query", query)
                        parameter("include_adult", "false")
                    }
                    if (response.status.value !in 200..299) return emptyList()
                    val res = response.body<TmdbMultiSearchResponseDto>().results
                    res.mapNotNull { dto ->
                        val isMovie = when (dto.mediaType) {
                            "movie" -> true
                            "tv" -> false
                            else -> return@mapNotNull null
                        }
                        val t = dto.title ?: dto.name ?: return@mapNotNull null
                        CandidateSearchItem(
                            id = dto.id,
                            displayTitle = t,
                            altTitle = dto.originalTitle ?: dto.originalName,
                            posterPath = dto.posterPath,
                            voteAverage = dto.voteAverage,
                            popularity = dto.popularity,
                            originalLanguage = dto.originalLanguage,
                            genreIds = dto.genreIds,
                            releaseDate = dto.releaseDate ?: dto.firstAirDate,
                            isMovie = isMovie
                        )
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: ImportNetworkFailureException) {
            throw e
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun pickBestCandidate(
        candidates: List<CandidateSearchItem>,
        expectedTitles: List<String>,
        expectedYear: Int?,
        hint: ImportMediaTypeHint,
        fallbackReadableTitle: String? = null
    ): Pair<MatchedMedia, Double>? {
        if (candidates.isEmpty()) return null
        var best: Pair<MatchedMedia, Double>? = null

        candidates.take(10).forEachIndexed { rank, candidate ->
            val score = scoreCandidate(candidate, rank, expectedTitles, expectedYear, hint)
            if (best == null || score > best.second) {
                val matched = candidateToMatchedMedia(candidate, hint, fallbackReadableTitle)
                best = matched to score
            }
        }
        return best
    }

    private fun scoreCandidate(
        candidate: CandidateSearchItem,
        rank: Int,
        expectedTitles: List<String>,
        expectedYear: Int?,
        hint: ImportMediaTypeHint
    ): Double {
        var score = 0.0
        val candidateTitles = listOfNotNull(candidate.displayTitle, candidate.altTitle)
            .map { ExternalListParsers.normalizeTitleForMatching(it) }
            .filter { it.isNotBlank() }

        var titleScore = 0.0
        for (expected in expectedTitles) {
            for (actual in candidateTitles) {
                val pairScore = when {
                    actual == expected -> 120.0
                    actual.startsWith(expected) || expected.startsWith(actual) -> 78.0
                    actual.contains(expected) || expected.contains(actual) -> 62.0
                    else -> tokenOverlapScore(expected, actual) * 65.0
                }
                if (pairScore > titleScore) titleScore = pairScore
            }
        }

        // Cross-script rescue: e.g. English/Romaji query on Ukrainian locale returning Ukrainian display title +
        // Japanese/Korean original title (TMDb already resolved the alias server-side).
        if (titleScore < 30.0) {
            val queryHasLatin = expectedTitles.any { it.containsLatinLetters() }
            val candidateHasLatin = candidateTitles.any { it.containsLatinLetters() }
            if (queryHasLatin && !candidateHasLatin) {
                titleScore = when (rank) {
                    0 -> 62.0
                    1 -> 42.0
                    2 -> 24.0
                    else -> titleScore
                }
            }
        }
        score += titleScore

        val candidateYear = candidate.releaseDate?.substringBefore("-")?.toIntOrNull()
        if (expectedYear != null && candidateYear != null) {
            val diff = abs(candidateYear - expectedYear)
            score += if (!candidate.isMovie) {
                // TV anthology / multi-season entries may reference a later season's release year.
                when {
                    diff == 0 -> 45.0
                    diff == 1 -> 24.0
                    candidateYear in (expectedYear - 6)..expectedYear -> 14.0
                    diff <= 3 -> 5.0
                    else -> -28.0
                }
            } else {
                when {
                    diff == 0 -> 45.0
                    diff == 1 -> 22.0
                    diff <= 3 -> 5.0
                    else -> -28.0
                }
            }
        }

        val isJapaneseAnime = candidate.originalLanguage == "ja" && candidate.genreIds?.contains(16) == true
        val isAsianAnimation = candidate.originalLanguage in setOf("ja", "zh", "cn", "ko") &&
            candidate.genreIds?.contains(16) == true
        when (hint) {
            ImportMediaTypeHint.ANIME_SERIES, ImportMediaTypeHint.ANIME_MOVIE -> {
                score += when {
                    isJapaneseAnime -> 55.0
                    isAsianAnimation -> 50.0
                    candidate.genreIds?.contains(16) == true -> 25.0
                    else -> -25.0
                }
            }
            ImportMediaTypeHint.MOVIE -> {
                if (candidate.isMovie) score += 18.0
            }
            ImportMediaTypeHint.SERIES -> {
                if (!candidate.isMovie) score += 18.0
            }
            ImportMediaTypeHint.AUTO -> Unit
        }

        if (!candidate.posterPath.isNullOrBlank()) score += 8.0
        val pop = candidate.popularity ?: 0.0
        if (pop > 0.0) {
            score += min(16.0, ln(pop + 1.0) * 2.8)
        }
        return score
    }

    private fun String.containsLatinLetters(): Boolean = any { ch -> ch in 'a'..'z' || ch in 'A'..'Z' }

    private fun String.containsUnreadableCjkScript(): Boolean = any { ch ->
        ch in '\u3040'..'\u30FF' ||
            ch in '\u4E00'..'\u9FFF' ||
            ch in '\u3400'..'\u4DBF' ||
            ch in '\uAC00'..'\uD7AF'
    }

    private fun tokenOverlapScore(a: String, b: String): Double {
        val tokensA = a.split(" ").filter { it.length >= 2 }.toSet()
        val tokensB = b.split(" ").filter { it.length >= 2 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return 0.0
        val intersection = tokensA.intersect(tokensB).size
        val union = tokensA.union(tokensB).size
        return intersection.toDouble() / union.toDouble()
    }

    private fun candidateToMatchedMedia(
        candidate: CandidateSearchItem,
        hint: ImportMediaTypeHint,
        fallbackReadableTitle: String? = null
    ): MatchedMedia {
        val isTmdbAnime = candidate.originalLanguage in setOf("ja", "zh", "cn", "ko") &&
            candidate.genreIds?.contains(16) == true
        val mediaType = when {
            isTmdbAnime && (candidate.originalLanguage == "ja" || hint == ImportMediaTypeHint.ANIME_SERIES || hint == ImportMediaTypeHint.ANIME_MOVIE) -> MediaType.ANIME
            hint == ImportMediaTypeHint.ANIME_SERIES || hint == ImportMediaTypeHint.ANIME_MOVIE -> MediaType.ANIME
            candidate.isMovie -> MediaType.MOVIE
            else -> MediaType.SERIAL
        }
        val formattedRating = candidate.voteAverage?.let { (round(it * 10) / 10).toString() } ?: "0.0"
        val releaseYear = candidate.releaseDate?.substringBefore("-").orEmpty()
        val resolvedTitle = if (candidate.displayTitle.containsUnreadableCjkScript() && !fallbackReadableTitle.isNullOrBlank()) {
            fallbackReadableTitle
        } else {
            candidate.displayTitle
        }
        return MatchedMedia(
            preview = MediaPreview(
                id = candidate.id,
                title = resolvedTitle,
                posterUrl = candidate.posterPath?.let { "$POSTER_BASE$it" }.orEmpty(),
                rating = formattedRating,
                isMovie = candidate.isMovie,
                mediaType = mediaType
            ),
            releaseYear = releaseYear
        )
    }

    private fun dtoToMatchedMedia(
        dto: MediaListResponseDto,
        isMovie: Boolean,
        hint: ImportMediaTypeHint
    ): MatchedMedia {
        val isTmdbAnime = dto.originalLanguage == "ja" && dto.genreIds?.contains(16) == true
        val mediaType = when {
            isTmdbAnime -> MediaType.ANIME
            hint == ImportMediaTypeHint.ANIME_SERIES || hint == ImportMediaTypeHint.ANIME_MOVIE -> MediaType.ANIME
            isMovie -> MediaType.MOVIE
            else -> MediaType.SERIAL
        }
        val formattedRating = dto.voteAverage?.let { (round(it * 10) / 10).toString() } ?: "0.0"
        val releaseYear = (dto.releaseDate ?: dto.firstAirDate)?.substringBefore("-").orEmpty()
        return MatchedMedia(
            preview = MediaPreview(
                id = dto.id,
                title = dto.title ?: dto.name ?: "Unknown",
                posterUrl = dto.posterPath?.let { "$POSTER_BASE$it" }.orEmpty(),
                rating = formattedRating,
                isMovie = isMovie,
                mediaType = mediaType
            ),
            releaseYear = releaseYear
        )
    }
}
