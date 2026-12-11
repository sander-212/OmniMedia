package dev.sander212.omnimedia.features.media.data.repository

import dev.sander212.omnimedia.core.utils.getPrimaryTmdbLanguage
import dev.sander212.omnimedia.core.utils.isUkrainianOrRussianLocale
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverCardItem
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverFilters
import dev.sander212.omnimedia.features.discover.domain.model.DiscoverRatingSource
import dev.sander212.omnimedia.features.media.data.mapper.toDomain
import dev.sander212.omnimedia.features.media.data.remote.dto.ActorCreditDto
import dev.sander212.omnimedia.features.media.data.remote.dto.ActorDetailDto
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponse
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaListResponseDto
import dev.sander212.omnimedia.features.media.domain.model.ActorCredit
import dev.sander212.omnimedia.features.media.domain.model.ActorDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import dev.sander212.omnimedia.features.media.domain.model.MediaKey
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.model.MediaType
import dev.sander212.omnimedia.features.media.domain.model.SearchFilters
import dev.sander212.omnimedia.features.media.domain.repository.MediaRepository
import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.time.Clock

private data class CachedEntry<T>(
    val value: T,
    val cachedAtMs: Long
)

class MediaRepositoryImpl(
    private val httpClient: HttpClient
) : MediaRepository {

    companion object {
        private const val DETAIL_CACHE_TTL_MS = 15 * 60 * 1000L
        private const val LIST_CACHE_TTL_MS = 5 * 60 * 1000L
        private const val MAX_DETAIL_CACHE_SIZE = 120
        private const val MAX_ACTOR_CACHE_SIZE = 60
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val detailCache = linkedMapOf<String, CachedEntry<MediaDetail>>()
    private val actorCache = linkedMapOf<String, CachedEntry<ActorDetail>>()
    private val listCache = linkedMapOf<String, CachedEntry<List<MediaPreview>>>()
    private val inFlightLists = mutableMapOf<String, Deferred<Result<List<MediaPreview>>>>()

    override fun prefetchHomeAndSearch() {
        scope.launch {
            launch { getTrendingMovies() }
            launch { getTrendingSerials() }
            launch { getAnime() }
            launch { getTrendingAll() }
        }
    }

    private val ANIME_KEYWORD = "210024"
    // Verified TMDb keyword IDs: hentai (198385), ecchi (195669), erotica (325693), softcore (155477)
    private val ADULT_KEYWORDS = "198385|195669|325693|155477"
    private val ANIME_AND_ADULT_KEYWORDS = "$ANIME_KEYWORD|$ADULT_KEYWORDS"
    // Verified mature keywords for G/PG exclusions & R/TV-MA anime:
    // horror (315058), supernatural horror (256183), psychological horror (295907),
    // demonic possession (161261), serial killer (10714), psychological thriller (12565), gore (10292)
    private val MATURE_CERT_KEYWORDS = listOf("315058", "256183", "295907", "161261", "10714", "12565", "10292")

    private val ANIME_EXCLUDED_GENRES_SET = setOf(10767, 10764, 10763, 99)
    private val ANIME_EXCLUDED_TV_GENRES = "10767|10764|10763|99"
    private val DARK_MATURE_GENRE_IDS = setOf(27, 53, 80, 10752)

    private fun shouldExcludeKidsFamily(selectedGenres: Set<Int>): Boolean {
        return selectedGenres.any { it in DARK_MATURE_GENRE_IDS } &&
            10762 !in selectedGenres &&
            10751 !in selectedGenres
    }

    private fun isAnimeDto(dto: MediaListResponseDto): Boolean {
        return dto.originalLanguage == "ja" && dto.genreIds?.contains(16) == true
    }

    private fun isValidAnimeItem(dto: MediaListResponseDto): Boolean {
        val genres = dto.genreIds.orEmpty()
        return genres.none { it in ANIME_EXCLUDED_GENRES_SET }
    }

    private fun isSafeTitle(dto: MediaListResponseDto): Boolean {
        val titleLower = (dto.title ?: dto.name ?: "").lowercase()
        return !titleLower.contains("hentai") && !titleLower.contains("porn")
    }

    private fun String.containsCyrillic(): Boolean {
        return this.any { ch -> ch in '\u0400'..'\u04FF' }
    }

    private fun String.containsUnreadableScript(): Boolean {
        return this.any { ch ->
            ch in '\u3040'..'\u30FF' ||
            ch in '\u4E00'..'\u9FFF' ||
            ch in '\u3400'..'\u4DBF' ||
            ch in '\uAC00'..'\uD7AF'
        }
    }

    private fun mergeDtosWithFallback(
        baseList: List<MediaListResponseDto>,
        fallbackList: List<MediaListResponseDto>,
        preferCyrillicTitle: Boolean
    ): List<MediaListResponseDto> {
        if (fallbackList.isEmpty()) return baseList
        val fallbackMap = fallbackList.associateBy { MediaKey.canonical(it.id, it.title != null) }
        return baseList.map { dto ->
            val fb = fallbackMap[MediaKey.canonical(dto.id, dto.title != null)] ?: return@map dto
            val rawTitle = dto.title ?: dto.name ?: ""
            val fbTitle = fb.title ?: fb.name ?: ""
            val shouldUseFallbackTitle = if (preferCyrillicTitle) {
                !rawTitle.containsCyrillic() && (
                    fbTitle.containsCyrillic() ||
                        ((rawTitle.isBlank() || rawTitle.containsUnreadableScript()) &&
                            fbTitle.isNotBlank() && !fbTitle.containsUnreadableScript())
                )
            } else {
                (rawTitle.isBlank() || rawTitle.containsUnreadableScript()) &&
                    fbTitle.isNotBlank() && !fbTitle.containsUnreadableScript()
            }

            dto.copy(
                title = if (dto.title != null && shouldUseFallbackTitle) (fb.title ?: dto.title) else dto.title,
                name = if (dto.name != null && shouldUseFallbackTitle) (fb.name ?: dto.name) else dto.name,
                posterPath = dto.posterPath?.takeIf { it.isNotBlank() } ?: fb.posterPath,
                overview = dto.overview?.takeIf { it.isNotBlank() } ?: fb.overview?.takeIf { it.isNotBlank() }
            )
        }
    }

    private suspend fun fetchListWithFallback(
        endpoint: String,
        block: HttpRequestBuilder.() -> Unit
    ): List<MediaListResponseDto> {
        val primaryResults = httpClient.get(endpoint) {
            block()
        }.body<MediaListResponse>().results

        if (!isUkrainianOrRussianLocale() || primaryResults.isEmpty()) {
            return primaryResults
        }

        val needsRuFallback = primaryResults.any { dto ->
            val rawTitle = dto.title ?: dto.name ?: ""
            (dto.title != null || dto.name != null) && (
                rawTitle.isBlank() ||
                    rawTitle.containsUnreadableScript() ||
                    !rawTitle.containsCyrillic() ||
                    dto.posterPath.isNullOrBlank()
                )
        }

        val afterRu = if (needsRuFallback) {
            try {
                val ruResults = httpClient.get(endpoint) {
                    block()
                    url.parameters["language"] = "ru-RU"
                }.body<MediaListResponse>().results
                mergeDtosWithFallback(primaryResults, ruResults, preferCyrillicTitle = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                primaryResults
            }
        } else {
            primaryResults
        }

        val needsEnFallback = afterRu.any { dto ->
            val rawTitle = dto.title ?: dto.name ?: ""
            (dto.title != null || dto.name != null) && (
                rawTitle.isBlank() ||
                    rawTitle.containsUnreadableScript() ||
                    dto.posterPath.isNullOrBlank()
                )
        }

        if (!needsEnFallback) {
            return afterRu
        }

        return try {
            val enResults = httpClient.get(endpoint) {
                block()
                url.parameters["language"] = "en-US"
            }.body<MediaListResponse>().results
            mergeDtosWithFallback(afterRu, enResults, preferCyrillicTitle = false)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            afterRu
        }
    }

    private fun mapToMovieGenres(genres: Set<Int>): Set<Int> {
        return genres.mapNotNull { id ->
            when (id) {
                10762 -> 10751
                10764, 10767 -> null
                else -> id
            }
        }.toSet()
    }

    private fun mapToTvDirectGenres(genres: Set<Int>): Set<Int> {
        return genres.mapNotNull { id ->
            when (id) {
                28, 12 -> 10759
                878, 14 -> 10765
                10752 -> 10768
                53 -> 9648
                10749, 27, 36, 10402 -> null
                else -> id
            }
        }.toSet()
    }

    private fun mapToTvKeywords(genres: Set<Int>): String? {
        val keywordIds = mutableListOf<String>()
        if (10749 in genres) {
            // Romance: romance, romantic comedy, love triangle, first love
            keywordIds.addAll(listOf("9840", "389245", "128", "157303"))
        }
        if (27 in genres) {
            // Horror: horror, supernatural horror, psychological horror, survival horror,
            // slasher, demonic possession, zombie, body horror
            keywordIds.addAll(listOf("315058", "256183", "295907", "50009", "12339", "161261", "12377", "283085"))
        }
        if (36 in genres) {
            // History: period drama, historical, historical fiction, samurai, world war ii
            keywordIds.addAll(listOf("15060", "15126", "12995", "1462", "1956"))
        }
        if (10402 in genres) {
            // Music: music, musical, concert, rock band, band, musician, singer, idol
            keywordIds.addAll(listOf("283297", "4344", "6029", "18001", "311916", "4048", "10229", "287664"))
        }
        return keywordIds.distinct().joinToString("|").takeIf { it.isNotEmpty() }
    }

    private fun mapToTvFallbackGenres(genres: Set<Int>): Set<Int> {
        return genres.flatMap { id ->
            when (id) {
                28, 12 -> listOf(10759)
                878, 14 -> listOf(10765)
                10752 -> listOf(10768)
                53 -> listOf(9648, 80, 10759) // Thriller on TV -> Mystery, Crime, Action & Adventure
                10749 -> listOf(18, 35)       // Romance -> Drama, Comedy
                27 -> listOf(9648)            // Horror -> Mystery only (never broad Sci-Fi & Fantasy 10765)
                36 -> listOf(10768, 18)       // History -> War & Politics, Drama
                10402 -> listOf(35, 18)       // Music -> Comedy, Drama
                else -> listOf(id)
            }
        }.toSet()
    }

    private fun matchesClientSideGenres(dtoGenreIds: List<Int>?, selectedGenres: Set<Int>): Boolean {
        if (selectedGenres.isEmpty()) return true
        val actualIds = dtoGenreIds?.toSet() ?: return false
        if (shouldExcludeKidsFamily(selectedGenres) && (10762 in actualIds || 10751 in actualIds)) {
            return false
        }
        return selectedGenres.any { selected ->
            val equivalents = when (selected) {
                28, 12 -> setOf(selected, 10759)
                14, 878 -> setOf(selected, 10765)
                10752 -> setOf(10752, 10768)
                53 -> setOf(53, 9648, 80, 10759)
                27 -> setOf(27, 9648)
                10749 -> setOf(10749, 18, 35)
                36 -> setOf(36, 10768, 18)
                10402 -> setOf(10402, 35, 18)
                10762 -> setOf(10762, 10751)
                else -> setOf(selected)
            }
            actualIds.any { it in equivalents }
        }
    }

    private fun matchesDateFilters(dto: MediaListResponseDto, filters: SearchFilters?): Boolean {
        if (filters == null) return true
        if (filters.exactYear.isEmpty() && filters.decades.isEmpty()) return true
        val dateString = dto.releaseDate ?: dto.firstAirDate ?: ""
        val releaseYear = dateString.substringBefore("-").toIntOrNull() ?: return false
        return when {
            filters.exactYear.isNotEmpty() -> releaseYear.toString() == filters.exactYear
            filters.decades.isNotEmpty() -> filters.decades.any { decade -> releaseYear in decade..(decade + 9) }
            else -> true
        }
    }

    private fun matchesClientSideCert(dto: MediaListResponseDto, rawCert: String?, selectedGenres: Set<Int>): Boolean {
        if (rawCert.isNullOrBlank()) return true
        val genres = dto.genreIds.orEmpty().toSet()
        return when (rawCert) {
            "G", "TV-G" -> {
                val forbidden = setOf(27, 53, 80, 10752, 10768) - selectedGenres
                genres.none { it in forbidden }
            }
            "PG", "TV-PG" -> {
                val forbidden = setOf(27, 80) - selectedGenres
                genres.none { it in forbidden }
            }
            "PG-13", "TV-14" -> {
                val forbidden = setOf(10762) - selectedGenres
                genres.none { it in forbidden }
            }
            "R", "NC-17", "TV-MA" -> {
                val forbidden = setOf(10762, 10751) - selectedGenres
                genres.none { it in forbidden }
            }
            else -> true
        }
    }

    private fun getCachedList(key: String): List<MediaPreview>? {
        val fullKey = "${getPrimaryTmdbLanguage()}_$key"
        val entry = listCache[fullKey] ?: return null
        val now = Clock.System.now().toEpochMilliseconds()
        return if ((now - entry.cachedAtMs) < LIST_CACHE_TTL_MS) entry.value else null
    }

    private fun putCachedList(key: String, items: List<MediaPreview>) {
        if (items.isEmpty()) return
        val fullKey = "${getPrimaryTmdbLanguage()}_$key"
        listCache[fullKey] = CachedEntry(items, Clock.System.now().toEpochMilliseconds())
    }

    private suspend fun getOrFetchList(
        key: String,
        loader: suspend () -> List<MediaPreview>
    ): Result<List<MediaPreview>> {
        getCachedList(key)?.let { return Result.success(it) }
        val fullKey = "${getPrimaryTmdbLanguage()}_$key"
        inFlightLists[fullKey]?.let { existing ->
            if (existing.isActive) {
                return existing.await()
            }
        }
        val deferred = scope.async {
            try {
                val items = loader()
                putCachedList(key, items)
                Result.success(items)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                inFlightLists.remove(fullKey)
            }
        }
        inFlightLists[fullKey] = deferred
        return deferred.await()
    }

    override suspend fun getTrendingMovies(): Result<List<MediaPreview>> {
        return getOrFetchList("home_movies") {
            val results = fetchListWithFallback("discover/movie") {
                parameter("sort_by", "popularity.desc")
                parameter("include_adult", "false")
                parameter("vote_count.gte", "50")
                parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
            }
            results
                .filter { !isAnimeDto(it) && isSafeTitle(it) }
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
                .distinctBy { it.canonicalKey }
        }
    }

    override suspend fun getTrendingSerials(): Result<List<MediaPreview>> {
        return getOrFetchList("home_serials") {
            val results = fetchListWithFallback("discover/tv") {
                parameter("sort_by", "popularity.desc")
                parameter("include_adult", "false")
                parameter("vote_count.gte", "50")
                parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
            }
            results
                .filter { !isAnimeDto(it) && isSafeTitle(it) }
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
                .distinctBy { it.canonicalKey }
        }
    }

    override suspend fun getAnime(): Result<List<MediaPreview>> {
        return getOrFetchList("home_anime") {
            coroutineScope {
                val tvAnimeDeferred = async {
                    fetchListWithFallback("discover/tv") {
                        parameter("with_genres", "16")
                        parameter("without_genres", ANIME_EXCLUDED_TV_GENRES)
                        parameter("with_original_language", "ja")
                        parameter("without_keywords", ADULT_KEYWORDS)
                        parameter("sort_by", "popularity.desc")
                        parameter("include_adult", "false")
                        parameter("vote_count.gte", "50")
                    }
                }

                val movieAnimeDeferred = async {
                    fetchListWithFallback("discover/movie") {
                        parameter("with_genres", "16")
                        parameter("without_genres", "99")
                        parameter("with_original_language", "ja")
                        parameter("without_keywords", ADULT_KEYWORDS)
                        parameter("sort_by", "popularity.desc")
                        parameter("include_adult", "false")
                        parameter("vote_count.gte", "50")
                    }
                }

                val tvAnime = tvAnimeDeferred.await()
                val movieAnime = movieAnimeDeferred.await()

                (tvAnime + movieAnime)
                    .filter { isSafeTitle(it) && isValidAnimeItem(it) }
                    .distinctBy { MediaKey.canonical(it.id, it.title != null) }
                    .sortedByDescending { it.popularity ?: 0.0 }
                    .take(20)
                    .map { it.toDomain() }
                    .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
            }
        }
    }

    private sealed interface DetailFetchResult<out T> {
        data class Success<T>(val dto: T) : DetailFetchResult<T>
        data object NotFound : DetailFetchResult<Nothing>
        data class Failure(val error: Exception) : DetailFetchResult<Nothing>
    }

    private suspend fun fetchSingleMediaDetailDto(
        path: String,
        videoLangs: String
    ): DetailFetchResult<MediaDetailDto> {
        val httpResponse = httpClient.get(path) {
            parameter("append_to_response", "credits,videos,translations")
            parameter("include_video_language", videoLangs)
        }
        return when {
            httpResponse.status == HttpStatusCode.NotFound -> DetailFetchResult.NotFound
            httpResponse.status.value !in 200..299 -> DetailFetchResult.Failure(
                Exception("TMDb request failed with HTTP ${httpResponse.status.value} for $path")
            )
            else -> try {
                DetailFetchResult.Success(httpResponse.body<MediaDetailDto>())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DetailFetchResult.Failure(e)
            }
        }
    }

    override suspend fun getMediaDetails(id: Int, isMovie: Boolean): Result<MediaDetail> {
        val cacheKey = "${getPrimaryTmdbLanguage()}_${isMovie}_$id"
        val now = Clock.System.now().toEpochMilliseconds()
        detailCache[cacheKey]?.let { entry ->
            if ((now - entry.cachedAtMs) < DETAIL_CACHE_TTL_MS) {
                return Result.success(entry.value)
            }
        }

        return try {
            val primaryPath = if (isMovie) "movie/$id" else "tv/$id"
            val fallbackPath = if (isMovie) "tv/$id" else "movie/$id"
            val videoLangs = if (isUkrainianOrRussianLocale()) "uk,ru,en,ja,null" else "en,ja,null"

            val response = when (val primary = fetchSingleMediaDetailDto(primaryPath, videoLangs)) {
                is DetailFetchResult.Success -> primary.dto
                is DetailFetchResult.Failure -> throw primary.error
                DetailFetchResult.NotFound -> when (val fallback = fetchSingleMediaDetailDto(fallbackPath, videoLangs)) {
                    is DetailFetchResult.Success -> fallback.dto
                    is DetailFetchResult.Failure -> throw fallback.error
                    DetailFetchResult.NotFound -> throw Exception("Media not found on TMDb (id=$id)")
                }
            }

            val domain = response.toDomain()
            if (detailCache.size >= MAX_DETAIL_CACHE_SIZE) {
                val oldestKey = detailCache.keys.firstOrNull()
                if (oldestKey != null) detailCache.remove(oldestKey)
            }
            detailCache[cacheKey] = CachedEntry(domain, Clock.System.now().toEpochMilliseconds())
            Result.success(domain)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun fetchActorDetailDto(actorId: Int, languageOverride: String? = null): DetailFetchResult<ActorDetailDto> {
        val httpResponse = httpClient.get("person/$actorId") {
            parameter("append_to_response", "combined_credits")
            if (languageOverride != null) {
                url.parameters["language"] = languageOverride
            }
        }
        return when {
            httpResponse.status == HttpStatusCode.NotFound -> DetailFetchResult.NotFound
            httpResponse.status.value !in 200..299 -> DetailFetchResult.Failure(
                Exception("TMDb request failed with HTTP ${httpResponse.status.value} for person/$actorId")
            )
            else -> try {
                DetailFetchResult.Success(httpResponse.body<ActorDetailDto>())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                DetailFetchResult.Failure(e)
            }
        }
    }

    override suspend fun getActorDetail(actorId: Int): Result<ActorDetail> {
        if (actorId <= 0) return Result.failure(IllegalArgumentException("Invalid actor id"))
        val cacheKey = "${getPrimaryTmdbLanguage()}_$actorId"
        val now = Clock.System.now().toEpochMilliseconds()
        actorCache[cacheKey]?.let { entry ->
            if ((now - entry.cachedAtMs) < DETAIL_CACHE_TTL_MS) {
                return Result.success(entry.value)
            }
        }

        return try {
            val primaryDto = when (val primary = fetchActorDetailDto(actorId)) {
                is DetailFetchResult.Success -> primary.dto
                is DetailFetchResult.Failure -> throw primary.error
                DetailFetchResult.NotFound -> throw Exception("Actor not found on TMDb (id=$actorId)")
            }

            val isUkOrRu = isUkrainianOrRussianLocale()
            val primaryCast = primaryDto.combinedCredits?.cast.orEmpty()

            val (ruDto, enDto) = if (isUkOrRu) {
                val needsFallback = primaryDto.biography.isNullOrBlank() ||
                    primaryCast.take(25).any { credit ->
                        val t = credit.title ?: credit.name ?: ""
                        t.isBlank() || t.containsUnreadableScript() || !t.containsCyrillic() || credit.posterPath.isNullOrBlank()
                    }
                if (needsFallback) {
                    coroutineScope {
                        val ruDeferred = async {
                            try {
                                (fetchActorDetailDto(actorId, "ru-RU") as? DetailFetchResult.Success)?.dto
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                        val enDeferred = async {
                            try {
                                (fetchActorDetailDto(actorId, "en-US") as? DetailFetchResult.Success)?.dto
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                null
                            }
                        }
                        ruDeferred.await() to enDeferred.await()
                    }
                } else {
                    null to null
                }
            } else {
                null to null
            }

            val mergedBiography = listOf(
                primaryDto.biography,
                ruDto?.biography,
                enDto?.biography
            ).firstOrNull { !it.isNullOrBlank() }?.trim()

            val mergedName = primaryDto.name.takeIf { it.isNotBlank() }
                ?: ruDto?.name?.takeIf { it.isNotBlank() }
                ?: enDto?.name?.takeIf { it.isNotBlank() }
                ?: ""

            val mergedProfilePath = primaryDto.profilePath?.takeIf { it.isNotBlank() }
                ?: ruDto?.profilePath?.takeIf { it.isNotBlank() }
                ?: enDto?.profilePath?.takeIf { it.isNotBlank() }

            val mergedPlaceOfBirth = primaryDto.placeOfBirth?.takeIf { it.isNotBlank() }
                ?: enDto?.placeOfBirth?.takeIf { it.isNotBlank() }

            val mergedDepartment = primaryDto.knownForDepartment?.takeIf { it.isNotBlank() }
                ?: enDto?.knownForDepartment?.takeIf { it.isNotBlank() }

            val ruCastMap = ruDto?.combinedCredits?.cast.orEmpty().associateBy { "${it.mediaType}_${it.id}" }
            val enCastMap = enDto?.combinedCredits?.cast.orEmpty().associateBy { "${it.mediaType}_${it.id}" }

            val posterBaseUrl = "https://image.tmdb.org/t/p/w500"
            val profileBaseUrl = "https://image.tmdb.org/t/p/h632"

            val rawCredits = primaryCast.mapNotNull { credit ->
                val rawMediaType = credit.mediaType?.lowercase()
                if (rawMediaType != "movie" && rawMediaType != "tv") return@mapNotNull null
                if (credit.adult == true) return@mapNotNull null

                val genres = credit.genreIds.orEmpty()
                // Filter out talk shows and news broadcasts so actor filmography focuses on movies, series & anime.
                if (10767 in genres || 10763 in genres) return@mapNotNull null

                val key = "${credit.mediaType}_${credit.id}"
                val ruCredit = ruCastMap[key]
                val enCredit = enCastMap[key]

                val primaryTitle = (credit.title ?: credit.name ?: "").trim()
                val ruTitle = (ruCredit?.title ?: ruCredit?.name ?: "").trim()
                val enTitle = (enCredit?.title ?: enCredit?.name ?: "").trim()

                val resolvedTitle = if (isUkOrRu) {
                    when {
                        primaryTitle.isNotBlank() && primaryTitle.containsCyrillic() -> primaryTitle
                        ruTitle.isNotBlank() && ruTitle.containsCyrillic() -> ruTitle
                        primaryTitle.isNotBlank() && !primaryTitle.containsUnreadableScript() -> primaryTitle
                        enTitle.isNotBlank() && !enTitle.containsUnreadableScript() -> enTitle
                        ruTitle.isNotBlank() -> ruTitle
                        else -> primaryTitle
                    }
                } else {
                    primaryTitle.ifBlank { enTitle }
                }

                if (resolvedTitle.isBlank()) return@mapNotNull null
                val titleLower = resolvedTitle.lowercase()
                if (titleLower.contains("hentai") || titleLower.contains("porn")) return@mapNotNull null

                val character = credit.character?.trim()?.takeIf { it.isNotBlank() }
                    ?: enCredit?.character?.trim()?.takeIf { it.isNotBlank() }
                    ?: ""

                // Exclude self/guest reality appearances (award ceremonies, variety shows).
                if (10764 in genres) {
                    val charLower = character.lowercase()
                    if (charLower.isBlank() ||
                        charLower == "self" ||
                        charLower == "himself" ||
                        charLower == "herself" ||
                        charLower.startsWith("self ") ||
                        charLower.startsWith("self -")
                    ) {
                        return@mapNotNull null
                    }
                }

                val resolvedPosterPath = credit.posterPath?.takeIf { it.isNotBlank() }
                    ?: ruCredit?.posterPath?.takeIf { it.isNotBlank() }
                    ?: enCredit?.posterPath?.takeIf { it.isNotBlank() }

                val isMovie = rawMediaType == "movie"
                val mediaType = when {
                    credit.originalLanguage == "ja" && 16 in genres -> MediaType.ANIME
                    isMovie -> MediaType.MOVIE
                    else -> MediaType.SERIAL
                }

                val formattedRating = credit.voteAverage?.let {
                    ((it * 10.0).roundToInt() / 10.0).toString()
                } ?: "0.0"

                val rawDate = credit.releaseDate ?: credit.firstAirDate ?: ""
                val year = if (rawDate.length >= 4) rawDate.take(4) else ""

                ActorCredit(
                    media = MediaPreview(
                        id = credit.id,
                        title = resolvedTitle,
                        posterUrl = resolvedPosterPath?.let { "$posterBaseUrl$it" } ?: "",
                        rating = formattedRating,
                        isMovie = isMovie,
                        mediaType = mediaType
                    ),
                    character = character,
                    releaseYear = year,
                    popularity = credit.popularity ?: 0.0,
                    voteCount = credit.voteCount ?: 0
                )
            }

            // Deduplicate multi-role credits for the same movie/series, keeping the strongest entry.
            val dedupedByMedia = linkedMapOf<String, ActorCredit>()
            for (credit in rawCredits) {
                val mediaKey = credit.media.canonicalKey
                val existing = dedupedByMedia[mediaKey]
                if (existing == null) {
                    dedupedByMedia[mediaKey] = credit
                } else {
                    val mergedChar = when {
                        existing.character.isBlank() -> credit.character
                        credit.character.isBlank() || existing.character.equals(credit.character, ignoreCase = true) -> existing.character
                        else -> "${existing.character} / ${credit.character}"
                    }
                    val preferred = if (credit.popularity > existing.popularity || existing.media.posterUrl.isBlank()) credit else existing
                    dedupedByMedia[mediaKey] = preferred.copy(character = mergedChar)
                }
            }

            val allDeduped = dedupedByMedia.values.toList()
            val withPosters = allDeduped.filter { it.media.posterUrl.isNotBlank() }
            val finalCredits = (if (withPosters.isNotEmpty()) withPosters else allDeduped)
                .sortedWith(
                    compareByDescending<ActorCredit> { it.voteCount >= 20 }
                        .thenByDescending { it.popularity }
                        .thenByDescending { it.voteCount }
                        .thenByDescending { it.releaseYear }
                )

            val domain = ActorDetail(
                id = primaryDto.id,
                name = mergedName,
                profileUrl = mergedProfilePath?.let { "$profileBaseUrl$it" },
                biography = mergedBiography,
                birthday = primaryDto.birthday?.takeIf { it.isNotBlank() },
                deathday = primaryDto.deathday?.takeIf { it.isNotBlank() },
                placeOfBirth = mergedPlaceOfBirth,
                knownForDepartment = mergedDepartment,
                credits = finalCredits
            )

            if (actorCache.size >= MAX_ACTOR_CACHE_SIZE) {
                val oldestKey = actorCache.keys.firstOrNull()
                if (oldestKey != null) actorCache.remove(oldestKey)
            }
            actorCache[cacheKey] = CachedEntry(domain, Clock.System.now().toEpochMilliseconds())
            Result.success(domain)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getMediaList(type: MediaType, page: Int): Result<List<MediaPreview>> {
        return try {
            val results = when (type) {
                MediaType.MOVIE -> fetchListWithFallback("discover/movie") {
                    parameter("page", page)
                    parameter("sort_by", "popularity.desc")
                    parameter("include_adult", "false")
                    parameter("vote_count.gte", "50")
                    parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
                }.filter { !isAnimeDto(it) }

                MediaType.SERIAL -> fetchListWithFallback("discover/tv") {
                    parameter("page", page)
                    parameter("sort_by", "popularity.desc")
                    parameter("include_adult", "false")
                    parameter("vote_count.gte", "50")
                    parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
                }.filter { !isAnimeDto(it) }

                MediaType.ANIME -> coroutineScope {
                    val tvDeferred = async {
                        try {
                            Result.success(
                                fetchListWithFallback("discover/tv") {
                                    parameter("page", page)
                                    parameter("with_genres", "16")
                                    parameter("without_genres", ANIME_EXCLUDED_TV_GENRES)
                                    parameter("with_original_language", "ja")
                                    parameter("without_keywords", ADULT_KEYWORDS)
                                    parameter("sort_by", "popularity.desc")
                                    parameter("include_adult", "false")
                                    parameter("vote_count.gte", "30")
                                }
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                    val movieDeferred = async {
                        try {
                            Result.success(
                                fetchListWithFallback("discover/movie") {
                                    parameter("page", page)
                                    parameter("with_genres", "16")
                                    parameter("without_genres", "99")
                                    parameter("with_original_language", "ja")
                                    parameter("without_keywords", ADULT_KEYWORDS)
                                    parameter("sort_by", "popularity.desc")
                                    parameter("include_adult", "false")
                                    parameter("vote_count.gte", "30")
                                }
                            )
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }
                    val tvResult = tvDeferred.await()
                    val movieResult = movieDeferred.await()
                    if (tvResult.isFailure && movieResult.isFailure) {
                        throw tvResult.exceptionOrNull() ?: movieResult.exceptionOrNull()!!
                    }
                    (tvResult.getOrDefault(emptyList()) + movieResult.getOrDefault(emptyList()))
                        .filter { isValidAnimeItem(it) }
                        .distinctBy { MediaKey.canonical(it.id, it.title != null) }
                        .sortedByDescending { it.popularity ?: 0.0 }
                }
            }
            val items = results
                .filter { isSafeTitle(it) }
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getTrendingAll(): Result<List<MediaPreview>> {
        return getOrFetchList("trending_all") {
            val results = fetchListWithFallback("trending/all/week") {
                parameter("include_adult", "false")
            }

            results
                .filter { it.title != null || it.name != null }
                .filter { isSafeTitle(it) }
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }
                .distinctBy { it.canonicalKey }
        }
    }

    override suspend fun getMediaByGenre(genreId: Int, page: Int): Result<List<MediaPreview>> {
        return try {
            coroutineScope {
                val genreSet = setOf(genreId)
                val movieGenres = mapToMovieGenres(genreSet)
                val tvDirectGenres = mapToTvDirectGenres(genreSet)
                val tvKeywords = mapToTvKeywords(genreSet)
                val excludeKidsFamily = shouldExcludeKidsFamily(genreSet)

                val tvDeferred = async {
                    try {
                        Result.success(
                            fetchListWithFallback("discover/tv") {
                                if (genreId == 53) {
                                    parameter("with_genres", "9648|80")
                                } else if (tvDirectGenres.isNotEmpty()) {
                                    parameter("with_genres", tvDirectGenres.joinToString(","))
                                }
                                if (tvKeywords != null) {
                                    parameter("with_keywords", tvKeywords)
                                }
                                if (excludeKidsFamily) {
                                    parameter("without_genres", "10762|10751")
                                }
                                parameter("page", page)
                                parameter("sort_by", "popularity.desc")
                                parameter("include_adult", "false")
                                parameter("without_keywords", ADULT_KEYWORDS)
                            }
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }
                val movieDeferred = async<Result<List<MediaListResponseDto>>?> {
                    if (movieGenres.isEmpty()) return@async null
                    try {
                        Result.success(
                            fetchListWithFallback("discover/movie") {
                                parameter("with_genres", movieGenres.joinToString(","))
                                if (excludeKidsFamily) {
                                    parameter("without_genres", "10751")
                                }
                                parameter("page", page)
                                parameter("sort_by", "popularity.desc")
                                parameter("include_adult", "false")
                                parameter("without_keywords", ADULT_KEYWORDS)
                            }
                        )
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        Result.failure(e)
                    }
                }

                val tvResult = tvDeferred.await()
                val movieResult = movieDeferred.await()
                val executed = listOfNotNull(tvResult, movieResult)
                if (executed.isNotEmpty() && executed.all { it.isFailure }) {
                    return@coroutineScope Result.failure(executed.first().exceptionOrNull()!!)
                }

                val tvResults = tvResult.getOrDefault(emptyList())
                val movieResults = movieResult?.getOrDefault(emptyList()).orEmpty()

                val combined = (tvResults + movieResults)
                    .filter { isSafeTitle(it) }
                    .distinctBy { MediaKey.canonical(it.id, it.title != null) }
                    .sortedByDescending { it.popularity ?: 0.0 }
                    .map { it.toDomain() }
                    .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") && (it.rating.toDoubleOrNull() ?: 0.0) > 0.0 }

                Result.success(combined)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun searchMedia(
        query: String,
        categoryIndex: Int,
        page: Int,
        filters: SearchFilters?
    ): Result<List<MediaPreview>> {
        return try {
            val selectedGenres = filters?.genres.orEmpty()
            val selectedDecades = filters?.decades.orEmpty()
            val rawCert = filters?.certification?.takeIf { it.isNotEmpty() }

            val rawResults = if (query.isNotBlank()) {
                val endpoint = when (categoryIndex) {
                    1 -> "search/movie"
                    2 -> "search/tv"
                    else -> "search/multi"
                }

                val primaryList = fetchListWithFallback(endpoint) {
                    parameter("query", query)
                    parameter("page", page)
                    parameter("include_adult", "false")
                }

                if (primaryList.isEmpty() && isUkrainianOrRussianLocale()) {
                    try {
                        httpClient.get(endpoint) {
                            parameter("query", query)
                            parameter("page", page)
                            parameter("include_adult", "false")
                            url.parameters["language"] = "en-US"
                        }.body<MediaListResponse>().results
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        emptyList()
                    }
                } else {
                    primaryList
                }
            } else {
                coroutineScope {
                    val movieGenres = mapToMovieGenres(selectedGenres)
                    val hasOnlyTvGenres = selectedGenres.isNotEmpty() && movieGenres.isEmpty()

                    val tvDirectGenres = mapToTvDirectGenres(selectedGenres)
                    val tvKeywords = mapToTvKeywords(selectedGenres)
                    val tvFallbackGenres = mapToTvFallbackGenres(selectedGenres)

                    val yearParam = filters?.exactYear?.takeIf { it.isNotEmpty() }
                    val minDecade = selectedDecades.minOrNull()
                    val maxDecade = selectedDecades.maxOrNull()
                    val dateGte = minDecade?.let { "$it-01-01" }
                    val dateLte = maxDecade?.let { "${it + 9}-12-31" }

                    val movieCert = when (rawCert) {
                        "TV-14" -> "PG-13"
                        "TV-MA" -> "R"
                        "TV-PG" -> "PG"
                        "TV-G" -> "G"
                        else -> rawCert
                    }

                    val excludeKidsFamily = shouldExcludeKidsFamily(selectedGenres)

                    val movieWithoutGenres = buildSet {
                        if (categoryIndex == 3) add(99)
                        if (excludeKidsFamily) add(10751)
                        when (rawCert) {
                            "G", "TV-G" -> addAll(setOf(27, 53, 80, 10752) - selectedGenres)
                            "PG", "TV-PG" -> addAll(setOf(27, 80) - selectedGenres)
                            "R", "NC-17", "TV-MA" -> addAll(setOf(10751, 10762) - selectedGenres)
                        }
                    }.joinToString("|").takeIf { it.isNotEmpty() }

                    val tvWithoutGenres = buildSet {
                        if (categoryIndex == 3) addAll(ANIME_EXCLUDED_GENRES_SET)
                        if (excludeKidsFamily) addAll(setOf(10762, 10751))
                        when (rawCert) {
                            "G", "TV-G" -> addAll(setOf(80, 9648, 10768) - tvDirectGenres)
                            "PG", "TV-PG" -> addAll(setOf(80, 10768) - tvDirectGenres)
                            "PG-13", "TV-14" -> addAll(setOf(10762) - tvDirectGenres)
                            "R", "NC-17", "TV-MA" -> addAll(setOf(10762, 10751) - tvDirectGenres)
                        }
                    }.joinToString("|").takeIf { it.isNotEmpty() }

                    val tvWithoutKeywords = buildList {
                        if (categoryIndex == 2) add(ANIME_KEYWORD)
                        addAll(ADULT_KEYWORDS.split("|"))
                        when (rawCert) {
                            "G", "TV-G", "PG", "TV-PG" -> addAll(MATURE_CERT_KEYWORDS)
                        }
                    }.distinct().joinToString("|")

                    val movieDeferred = async<Result<List<MediaListResponseDto>>?> {
                        if (categoryIndex == 2 || hasOnlyTvGenres) return@async null
                        try {
                            suspend fun queryMovies(
                                genreParam: String?,
                                certMode: String = "exact"
                            ): List<MediaListResponseDto> {
                                return fetchListWithFallback("discover/movie") {
                                    parameter("page", page)
                                    parameter("sort_by", "popularity.desc")
                                    parameter("include_adult", "false")

                                    if (categoryIndex == 3) {
                                        parameter("with_original_language", "ja")
                                        parameter("without_keywords", ADULT_KEYWORDS)
                                    } else if (categoryIndex == 1) {
                                        parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
                                    } else {
                                        parameter("without_keywords", ADULT_KEYWORDS)
                                    }

                                    movieWithoutGenres?.let { parameter("without_genres", it) }
                                    genreParam?.let { parameter("with_genres", it) }
                                    yearParam?.let { parameter("primary_release_year", it) }
                                    dateGte?.let { parameter("primary_release_date.gte", it) }
                                    dateLte?.let { parameter("primary_release_date.lte", it) }

                                    if (movieCert != null && certMode != "none") {
                                        parameter("certification_country", "US")
                                        when (certMode) {
                                            "exact" -> parameter("certification", movieCert)
                                            "broad" -> when (movieCert) {
                                                "PG-13" -> parameter("certification.lte", "PG-13")
                                                "NC-17" -> parameter("certification.gte", "R")
                                                "G" -> parameter("certification.lte", "PG")
                                                else -> parameter("certification", movieCert)
                                            }
                                        }
                                    }
                                }
                            }

                            val primaryGenreParam = if (categoryIndex == 3) {
                                (movieGenres + 16).joinToString(",")
                            } else {
                                movieGenres.joinToString(",").takeIf { it.isNotEmpty() }
                            }

                            var results = queryMovies(primaryGenreParam, certMode = "exact")

                            if (results.size < 6 && movieCert != null) {
                                val broadCertResults = queryMovies(primaryGenreParam, certMode = "broad")
                                results = (results + broadCertResults).distinctBy { it.id }
                            }

                            if (results.size < 6 && movieCert != null) {
                                val noCertResults = queryMovies(primaryGenreParam, certMode = "none")
                                    .filter { matchesClientSideCert(it, rawCert, selectedGenres) }
                                results = (results + noCertResults).distinctBy { it.id }
                            }
                            if (results.size < 6 && movieGenres.size > 1) {
                                val broader = if (categoryIndex == 3) {
                                    queryMovies("16", certMode = "none")
                                        .filter { matchesClientSideGenres(it.genreIds, selectedGenres) && matchesClientSideCert(it, rawCert, selectedGenres) }
                                } else {
                                    queryMovies(movieGenres.joinToString("|"), certMode = if (movieCert != null) "broad" else "none")
                                }
                                results = (results + broader).distinctBy { it.id }
                            }

                            val finalMovies = if (categoryIndex == 1) {
                                results.filter { !isAnimeDto(it) }
                            } else {
                                results
                            }
                            Result.success(finalMovies)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }

                    val tvDeferred = async<Result<List<MediaListResponseDto>>?> {
                        if (categoryIndex == 1) return@async null
                        try {
                            suspend fun queryTv(
                                genreParam: String?,
                                keywordParam: String?
                            ): List<MediaListResponseDto> {
                                return fetchListWithFallback("discover/tv") {
                                    parameter("page", page)
                                    parameter("sort_by", "popularity.desc")
                                    parameter("include_adult", "false")

                                    if (categoryIndex == 3) {
                                        parameter("with_original_language", "ja")
                                    }

                                    parameter("without_keywords", tvWithoutKeywords)
                                    tvWithoutGenres?.let { parameter("without_genres", it) }

                                    genreParam?.let { parameter("with_genres", it) }
                                    keywordParam?.let { parameter("with_keywords", it) }

                                    yearParam?.let { parameter("first_air_date_year", it) }
                                    dateGte?.let { parameter("first_air_date.gte", it) }
                                    dateLte?.let { parameter("first_air_date.lte", it) }
                                }
                            }

                            val defaultCertTvGenres: String? = if (selectedGenres.isEmpty() && rawCert != null) {
                                when (rawCert) {
                                    "G", "TV-G" -> if (categoryIndex == 3) "16,10751" else "10762|10751"
                                    "PG", "TV-PG" -> if (categoryIndex == 3) "16,10751" else "10751|10762|16|35"
                                    "PG-13", "TV-14" -> if (categoryIndex == 3) "16,10759" else "10759|10765|18|35|9648"
                                    "R", "NC-17", "TV-MA" -> if (categoryIndex == 3) "16,9648" else "80|9648|10768|18"
                                    else -> null
                                }
                            } else null

                            val primaryTvGenres = when {
                                defaultCertTvGenres != null -> defaultCertTvGenres
                                categoryIndex == 3 -> (tvDirectGenres + 16).joinToString(",")
                                selectedGenres == setOf(53) -> "9648|80"
                                else -> tvDirectGenres.joinToString(",").takeIf { it.isNotEmpty() }
                            }

                            var results = queryTv(primaryTvGenres, tvKeywords)

                            if (categoryIndex == 3 && results.size < 10) {
                                if (selectedGenres.isEmpty() && rawCert in setOf("R", "NC-17", "TV-MA")) {
                                    val actionMature = queryTv("16,10759", keywordParam = MATURE_CERT_KEYWORDS.joinToString("|"))
                                    val crimeMature = queryTv("16,80", keywordParam = null)
                                    results = (results + actionMature + crimeMature).distinctBy { it.id }
                                } else if (53 in selectedGenres) {
                                    val crimeAnime = queryTv("16,80", tvKeywords)
                                    val actionThrillerAnime = queryTv("16,10759", tvKeywords)
                                    results = (results + crimeAnime + actionThrillerAnime).distinctBy { it.id }
                                } else if (tvKeywords != null && tvDirectGenres.isNotEmpty() && results.size < 6) {
                                    // Keep strict genre keywords while relaxing secondary direct genre intersection
                                    val keywordOnlyAnime = queryTv("16", tvKeywords)
                                    results = (results + keywordOnlyAnime).distinctBy { it.id }
                                }
                            }

                            val shouldAllowUntaggedFallback = tvKeywords == null || (page == 1 && results.isEmpty())
                            if (results.size < 6 && shouldAllowUntaggedFallback && (tvKeywords != null || selectedGenres.isNotEmpty())) {
                                if (categoryIndex == 3) {
                                    val fallbackGenresList = tvFallbackGenres.take(2).map { g -> queryTv("16,$g", keywordParam = null) }.flatten()
                                    results = (results + fallbackGenresList).distinctBy { it.id }
                                } else {
                                    val fallbackParam = tvFallbackGenres.joinToString("|").takeIf { it.isNotEmpty() }
                                    val fallbackResults = queryTv(fallbackParam, keywordParam = null)
                                    results = (results + fallbackResults).distinctBy { it.id }
                                }
                            }

                            if (page == 1 && results.isEmpty() && categoryIndex == 3 && selectedGenres.isNotEmpty() && tvKeywords == null) {
                                val periodAnime = queryTv("16", keywordParam = null)
                                    .filter { matchesClientSideGenres(it.genreIds, selectedGenres) }
                                results = (results + periodAnime).distinctBy { it.id }
                            }

                            val finalTv = when (categoryIndex) {
                                2 -> results.filter { !isAnimeDto(it) }
                                3 -> results.filter { isValidAnimeItem(it) }
                                else -> results
                            }.filter { dto ->
                                if (excludeKidsFamily) {
                                    val g = dto.genreIds.orEmpty()
                                    10762 !in g && 10751 !in g
                                } else {
                                    true
                                }
                            }
                            Result.success(finalTv)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Result.failure(e)
                        }
                    }

                    val movieResult = movieDeferred.await()
                    val tvResult = tvDeferred.await()
                    val executed = listOfNotNull(movieResult, tvResult)
                    if (executed.isNotEmpty() && executed.all { it.isFailure }) {
                        throw executed.first().exceptionOrNull()!!
                    }

                    (movieResult?.getOrDefault(emptyList()).orEmpty() + tvResult?.getOrDefault(emptyList()).orEmpty())
                        .distinctBy { MediaKey.canonical(it.id, it.title != null) }
                        .filter { matchesDateFilters(it, filters) && matchesClientSideCert(it, rawCert, selectedGenres) }
                        .sortedByDescending { it.popularity ?: 0.0 }
                }
            }

            var filtered = rawResults
                .filter { it.title != null || it.name != null }
                .filter { isSafeTitle(it) }

            if (query.isNotBlank()) {
                filtered = filtered.filter { dto ->
                    val isAnime = isAnimeDto(dto)
                    when (categoryIndex) {
                        1 -> dto.title != null && !isAnime
                        2 -> dto.name != null && !isAnime
                        3 -> isAnime && isValidAnimeItem(dto)
                        else -> true
                    }
                }

                if (filters != null) {
                    filtered = filtered.filter { dto ->
                        val matchGenre = matchesClientSideGenres(dto.genreIds, filters.genres)
                        val matchYear = matchesDateFilters(dto, filters)
                        val matchCert = matchesClientSideCert(dto, rawCert, filters.genres)
                        matchGenre && matchYear && matchCert
                    }
                }
            }

            val items = filtered
                .distinctBy { MediaKey.canonical(it.id, it.title != null) }
                .map { it.toDomain() }
                .filter { it.posterUrl.isNotBlank() && !it.posterUrl.endsWith("null") }

            Result.success(items)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getDiscoverCandidates(
        filters: DiscoverFilters,
        page: Int,
        omniRatingsMap: Map<String, String>
    ): Result<List<DiscoverCardItem>> {
        return try {
            coroutineScope {
                val selectedGenres = filters.genres
                val selectedDecades = filters.decades
                val yearParam = filters.exactYear.takeIf { it.length == 4 }
                val minDecade = selectedDecades.minOrNull()
                val maxDecade = selectedDecades.maxOrNull()
                val dateGte = minDecade?.let { "$it-01-01" }
                val dateLte = maxDecade?.let { "${it + 9}-12-31" }
                val searchDateBridge = SearchFilters(
                    genres = selectedGenres,
                    decades = selectedDecades,
                    exactYear = yearParam.orEmpty()
                )

                val tmdbMinVote: Double? = if (
                    filters.minRating > 0.0 && filters.ratingSource == DiscoverRatingSource.TMDB
                ) filters.minRating else null
                val minVoteCount = if (
                    yearParam != null ||
                    selectedDecades.isNotEmpty() ||
                    filters.categoryIndex == 3 ||
                    99 in selectedGenres
                ) "20" else "50"

                val genreTargets: List<Int?> = if (selectedGenres.isEmpty()) {
                    listOf(null)
                } else {
                    selectedGenres.toList()
                }

                val tvWithoutKeywords = buildList {
                    if (filters.categoryIndex == 2) add(ANIME_KEYWORD)
                    addAll(ADULT_KEYWORDS.split("|"))
                }.distinct().joinToString("|")

                val perGenreDeferred = genreTargets.map { singleGenre ->
                    async {
                        val singleSet = if (singleGenre != null) setOf(singleGenre) else emptySet()
                        val singleMovieGenres = if (singleGenre != null) mapToMovieGenres(singleSet) else emptySet()
                        val tvDirect = mapToTvDirectGenres(singleSet)
                        val tvFallback = mapToTvFallbackGenres(singleSet)
                        val tvKw = mapToTvKeywords(singleSet)
                        val combinedTv = (tvDirect + tvFallback).distinct()
                        val excludeKidsFamily = shouldExcludeKidsFamily(singleSet)

                        val movieDeferred = async<Result<List<MediaListResponseDto>>?> {
                            if (filters.categoryIndex == 2 || (singleGenre != null && singleMovieGenres.isEmpty())) {
                                return@async null
                            }
                            try {
                                val genreParam = when {
                                    filters.categoryIndex == 3 && singleMovieGenres.isNotEmpty() -> {
                                        val g = singleMovieGenres.first()
                                        if (g == 16) "16" else "16,$g"
                                    }
                                    filters.categoryIndex == 3 -> "16"
                                    singleMovieGenres.isNotEmpty() -> singleMovieGenres.first().toString()
                                    else -> null
                                }
                                val movieWithoutGenres = buildSet {
                                    if (filters.categoryIndex == 3 && singleGenre != 99) add(99)
                                    if (excludeKidsFamily) add(10751)
                                }.joinToString("|").takeIf { it.isNotEmpty() }

                                val results = fetchListWithFallback("discover/movie") {
                                    parameter("page", page)
                                    parameter("sort_by", "popularity.desc")
                                    parameter("include_adult", "false")
                                    parameter("vote_count.gte", minVoteCount)
                                    tmdbMinVote?.let { parameter("vote_average.gte", it.toString()) }

                                    if (filters.categoryIndex == 3) {
                                        parameter("with_original_language", "ja")
                                        parameter("without_keywords", ADULT_KEYWORDS)
                                    } else if (filters.categoryIndex == 1) {
                                        parameter("without_keywords", ANIME_AND_ADULT_KEYWORDS)
                                    } else {
                                        parameter("without_keywords", ADULT_KEYWORDS)
                                    }

                                    movieWithoutGenres?.let { parameter("without_genres", it) }
                                    genreParam?.let { parameter("with_genres", it) }
                                    yearParam?.let { parameter("primary_release_year", it) }
                                    dateGte?.let { parameter("primary_release_date.gte", it) }
                                    dateLte?.let { parameter("primary_release_date.lte", it) }
                                }

                                Result.success(
                                    results.filter { dto ->
                                        val matchesType = if (filters.categoryIndex == 1) !isAnimeDto(dto) else true
                                        val matchesKidsGuard = if (excludeKidsFamily) {
                                            val g = dto.genreIds.orEmpty()
                                            10762 !in g && 10751 !in g
                                        } else true
                                        val matchesAnimeGenres = if (filters.categoryIndex == 3 && singleGenre != null) {
                                            matchesClientSideGenres(dto.genreIds, singleSet)
                                        } else {
                                            true
                                        }
                                        matchesType && matchesKidsGuard && matchesAnimeGenres
                                    }
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Result.failure(e)
                            }
                        }

                        val tvDeferred = async<Result<List<MediaListResponseDto>>?> {
                            if (filters.categoryIndex == 1) {
                                return@async null
                            }
                            try {
                                val genreParam = when {
                                    filters.categoryIndex == 3 && tvDirect.isNotEmpty() -> {
                                        val g = tvDirect.first()
                                        if (g == 16) "16" else "16,$g"
                                    }
                                    filters.categoryIndex == 3 -> "16"
                                    tvDirect.isEmpty() && tvKw != null -> null
                                    tvDirect.isNotEmpty() -> tvDirect.joinToString("|")
                                    combinedTv.isNotEmpty() -> combinedTv.joinToString("|")
                                    else -> null
                                }
                                val tvWithoutGenres = buildSet {
                                    if (filters.categoryIndex == 3) addAll(ANIME_EXCLUDED_GENRES_SET)
                                    if (excludeKidsFamily) addAll(setOf(10762, 10751))
                                }.joinToString("|").takeIf { it.isNotEmpty() }

                                val results = fetchListWithFallback("discover/tv") {
                                    parameter("page", page)
                                    parameter("sort_by", "popularity.desc")
                                    parameter("include_adult", "false")
                                    parameter("vote_count.gte", minVoteCount)
                                    tmdbMinVote?.let { parameter("vote_average.gte", it.toString()) }
                                    parameter("without_keywords", tvWithoutKeywords)

                                    if (filters.categoryIndex == 3) {
                                        parameter("with_original_language", "ja")
                                    }

                                    tvWithoutGenres?.let { parameter("without_genres", it) }
                                    genreParam?.let { parameter("with_genres", it) }
                                    if (tvDirect.isEmpty() && tvKw != null) {
                                        parameter("with_keywords", tvKw)
                                    }
                                    yearParam?.let { parameter("first_air_date_year", it) }
                                    dateGte?.let { parameter("first_air_date.gte", it) }
                                    dateLte?.let { parameter("first_air_date.lte", it) }
                                }

                                Result.success(
                                    results.filter { dto ->
                                        val matchesType = when (filters.categoryIndex) {
                                            2 -> !isAnimeDto(dto)
                                            3 -> isValidAnimeItem(dto)
                                            else -> true
                                        }
                                        val matchesKidsGuard = if (excludeKidsFamily) {
                                            val g = dto.genreIds.orEmpty()
                                            10762 !in g && 10751 !in g
                                        } else true
                                        val matchesGenres = if (filters.categoryIndex == 3 && singleGenre != null && tvKw == null) {
                                            matchesClientSideGenres(dto.genreIds, singleSet)
                                        } else {
                                            true
                                        }
                                        matchesType && matchesKidsGuard && matchesGenres
                                    }
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Result.failure(e)
                            }
                        }

                        val movieResult = movieDeferred.await()
                        val tvResult = tvDeferred.await()
                        val executed = listOfNotNull(movieResult, tvResult)
                        val items = (movieResult?.getOrDefault(emptyList()).orEmpty() +
                            tvResult?.getOrDefault(emptyList()).orEmpty()).shuffled()
                        Triple(
                            items,
                            executed.any { it.isSuccess },
                            executed.firstOrNull { it.isFailure }?.exceptionOrNull()
                        )
                    }
                }

                val perGenreOutcomes = perGenreDeferred.awaitAll()
                val anyBranchSucceeded = perGenreOutcomes.any { it.second }
                val firstError = perGenreOutcomes.firstNotNullOfOrNull { it.third }
                if (!anyBranchSucceeded && firstError != null) {
                    return@coroutineScope Result.failure(firstError)
                }

                val rawCombined = perGenreOutcomes
                    .flatMap { it.first }
                    .filter { it.title != null || it.name != null }
                    .filter { isSafeTitle(it) }
                    .filter { matchesDateFilters(it, searchDateBridge) }
                    .distinctBy { MediaKey.canonical(it.id, it.title != null) }

                val candidates = rawCombined.mapNotNull { dto ->
                    val domainPreview = dto.toDomain()
                    if (domainPreview.posterUrl.isBlank() || domainPreview.posterUrl.endsWith("null")) {
                        return@mapNotNull null
                    }
                    val tmdbRaw = dto.voteAverage ?: 0.0
                    if (tmdbRaw <= 0.0) return@mapNotNull null

                    val tmdbRounded = (tmdbRaw * 10.0).roundToInt() / 10.0
                    val formattedTmdb = tmdbRounded.toString()
                    val mediaKey = domainPreview.reviewKey
                    val omniVal = omniRatingsMap[mediaKey]?.toDoubleOrNull()
                    val formattedOmni = omniVal?.let { ((it * 10.0).roundToInt() / 10.0).toString() }
                    val combinedVal = if (omniVal != null) {
                        (((tmdbRounded + omniVal) / 2.0) * 10.0).roundToInt() / 10.0
                    } else {
                        tmdbRounded
                    }

                    val passesMinRating = when (filters.ratingSource) {
                        DiscoverRatingSource.TMDB -> tmdbRounded >= filters.minRating
                        DiscoverRatingSource.OMNI -> if (filters.minRating <= 0.0) {
                            true
                        } else {
                            omniVal != null && omniVal >= filters.minRating
                        }
                        DiscoverRatingSource.COMBINED -> combinedVal >= filters.minRating
                    }
                    if (!passesMinRating) return@mapNotNull null

                    val displayRating = when (filters.ratingSource) {
                        DiscoverRatingSource.TMDB -> formattedTmdb
                        DiscoverRatingSource.OMNI -> formattedOmni ?: formattedTmdb
                        DiscoverRatingSource.COMBINED -> combinedVal.toString()
                    }

                    val rawDate = dto.releaseDate ?: dto.firstAirDate ?: ""
                    val releaseYear = if (rawDate.length >= 4) rawDate.take(4) else ""

                    DiscoverCardItem(
                        id = dto.id,
                        title = domainPreview.title,
                        posterUrl = domainPreview.posterUrl,
                        tmdbRating = tmdbRounded,
                        formattedTmdbRating = formattedTmdb,
                        omniRating = omniVal,
                        formattedOmniRating = formattedOmni,
                        displayRating = displayRating,
                        overview = dto.overview?.trim().orEmpty(),
                        releaseYear = releaseYear,
                        genreIds = dto.genreIds.orEmpty(),
                        isMovie = domainPreview.isMovie,
                        mediaType = domainPreview.mediaType
                    )
                }

                Result.success(candidates.shuffled())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
