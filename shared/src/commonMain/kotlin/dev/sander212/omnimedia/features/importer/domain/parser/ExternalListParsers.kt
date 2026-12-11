package dev.sander212.omnimedia.features.importer.domain.parser

import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.model.ParsedImportEntry
import dev.sander212.omnimedia.features.importer.domain.model.ParsedSourceBatch
import dev.sander212.omnimedia.features.importer.domain.model.importPriority
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlin.math.roundToInt

object ExternalListParsers {

    private val jsonParser = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val imdbIdRegex = Regex("""\btt\d{5,10}\b""", RegexOption.IGNORE_CASE)
    private val trailingYearParenRegex = Regex("""\s*[\(\[]\s*((?:19|20)\d{2})\s*[\)\]]\s*$""")
    private val trailingYearDashRegex = Regex("""\s*[-–—|]\s*((?:19|20)\d{2})\s*$""")
    private val leadingBulletRegex = Regex("""^\s*(?:(?:\d+[.)]\s+)|(?:#\d+\s+)|(?:[-*•▪▸‣–—]\s+)|(?:\[[xX\s]\]\s+))+""")
    private val trailingRating10Regex = Regex("""\s*(?:[★⭐]\s*)?(\d{1,2}(?:[.,]\d)?)\s*/\s*10\s*$""")
    private val trailingRating5Regex = Regex("""\s*(?:[★⭐]\s*)?(\d(?:[.,]\d)?)\s*/\s*5\s*$""")
    private val trailingStarOnlyRegex = Regex("""\s*[★⭐]\s*(\d{1,2}(?:[.,]\d)?)\s*$""")
    private val animeSeasonSuffixRegex = Regex(
        """(?:[\s.:!\-–—]*(?:season\s*\d+|(?:\d+(?:st|nd|rd|th))\s*season|part\s*\d+|cour\s*\d+|final\s*season(?:\s*part\s*\d+)?|the\s*final\s*chapters|ova|specials?|\b(?:ii|iii|iv|v)\b|\s+[2-9]))+$""",
        RegexOption.IGNORE_CASE
    )

    fun parseImportedFile(
        fileName: String,
        rawContent: String,
        sourceHint: ImportSource,
        defaultListType: LibraryListType = LibraryListType.WATCHED,
        defaultMediaType: ImportMediaTypeHint = ImportMediaTypeHint.AUTO,
        treatFiveStarsAsFavorite: Boolean = false
    ): ParsedSourceBatch {
        val cleaned = rawContent.removePrefix("\uFEFF").trim()
        if (cleaned.isEmpty()) {
            return ParsedSourceBatch(
                source = sourceHint,
                sourceLabel = fileName.ifBlank { sourceHint.name },
                entries = emptyList()
            )
        }

        val lowerName = fileName.lowercase()
        val inferredList = inferListTypeFromFileName(lowerName, defaultListType)

        val entries = when {
            cleaned.startsWith("{") || cleaned.startsWith("[") || lowerName.endsWith(".json") -> {
                parseJsonExport(cleaned, inferredList, defaultMediaType)
            }
            cleaned.contains("<myanimelist", ignoreCase = true) ||
                cleaned.contains("<series_title>", ignoreCase = true) -> {
                parseMyAnimeListXml(cleaned)
            }
            cleaned.contains("<letterboxd:", ignoreCase = true) ||
                cleaned.contains("<rss", ignoreCase = true) -> {
                parseLetterboxdRss(cleaned, treatFiveStarsAsFavorite = treatFiveStarsAsFavorite)
            }
            lowerName.endsWith(".csv") || looksLikeCsv(cleaned) -> {
                parseCsvExport(
                    content = cleaned,
                    fileName = fileName,
                    sourceHint = sourceHint,
                    defaultListType = inferredList,
                    defaultMediaType = defaultMediaType,
                    treatFiveStarsAsFavorite = treatFiveStarsAsFavorite
                )
            }
            else -> {
                parsePlainTextList(
                    rawText = cleaned,
                    defaultListType = inferredList,
                    defaultMediaType = defaultMediaType
                )
            }
        }

        return finalizeBatch(
            source = sourceHint,
            sourceLabel = fileName.ifBlank { sourceHint.name },
            rawEntries = entries
        )
    }

    fun parseCsvExport(
        content: String,
        fileName: String = "",
        sourceHint: ImportSource = ImportSource.IMDB_FILE,
        defaultListType: LibraryListType = LibraryListType.WATCHED,
        defaultMediaType: ImportMediaTypeHint = ImportMediaTypeHint.AUTO,
        treatFiveStarsAsFavorite: Boolean = false
    ): List<ParsedImportEntry> {
        val rows = parseRfc4180Csv(content.removePrefix("\uFEFF"))
            .filter { row -> row.any { it.isNotBlank() } }
        if (rows.isEmpty()) return emptyList()

        // Letterboxd list CSVs have 2-3 metadata rows before the real header ("Position,Name,Year,URL,Description").
        val headerRowIndex = findBestHeaderRowIndex(rows)
        val headers = rows[headerRowIndex].map { normalizeHeader(it) }
        val dataRows = rows.drop(headerRowIndex + 1)
        if (dataRows.isEmpty()) return emptyList()

        val titleCol = findHeaderIndex(headers, listOf("title", "name", "seriestitle", "film", "movie", "show", "originaltitle"))
        if (titleCol < 0) {
            return parsePlainTextList(content, defaultListType, defaultMediaType)
        }

        val originalTitleCol = findHeaderIndex(headers, listOf("originaltitle", "romajititle", "englishtitle"))
        val yearCol = findHeaderIndex(headers, listOf("year", "releaseyear", "firstairyear", "airedyear"))
        val imdbCol = findHeaderIndex(headers, listOf("const", "imdbid", "imdb", "imdbconst"))
        val tmdbCol = findHeaderIndex(headers, listOf("tmdbid", "tmdb"))
        val typeCol = findHeaderIndex(headers, listOf("titletype", "mediatype", "type", "category", "format"))
        val statusCol = findHeaderIndex(headers, listOf("status", "list", "listtype", "mystatus", "watchstatus", "shelf"))
        val ratingCol = findHeaderIndex(headers, listOf("yourrating", "rating", "myscore", "score", "userrating", "stars"))
        val uriCol = findHeaderIndex(headers, listOf("letterboxduri", "url", "uri"))

        val isLetterboxdCsv = sourceHint == ImportSource.LETTERBOXD ||
            headers.any { it == "letterboxduri" } ||
            fileName.lowercase().contains("letterboxd") ||
            (headers.contains("name") && headers.contains("year") && headers.contains("date"))

        val isImdbCsv = headers.contains("const") && headers.contains("title")

        val rawRatings = if (ratingCol >= 0) {
            dataRows.mapNotNull { row ->
                row.getOrNull(ratingCol)?.trim()?.replace(",", ".")?.toDoubleOrNull()
            }
        } else {
            emptyList()
        }
        val useFiveStarScale = isLetterboxdCsv ||
            (ratingCol >= 0 && headers[ratingCol] == "stars") ||
            (rawRatings.isNotEmpty() && rawRatings.max() <= 5.0 && rawRatings.any { it % 1.0 != 0.0 })
        val useHundredScale = rawRatings.any { it > 10.0 }

        val inferredDefaultList = inferListTypeFromFileName(fileName.lowercase(), defaultListType)
        val parsed = mutableListOf<ParsedImportEntry>()

        dataRows.forEachIndexed { idx, row ->
            val rawTitle = row.getOrNull(titleCol)?.trim().orEmpty()
            if (rawTitle.isBlank()) return@forEachIndexed

            val altTitles = buildList {
                val orig = row.getOrNull(originalTitleCol)?.trim().orEmpty()
                if (orig.isNotBlank() && !orig.equals(rawTitle, ignoreCase = true)) {
                    add(orig)
                }
            }

            val year = row.getOrNull(yearCol)?.trim()?.take(4)?.toIntOrNull()?.takeIf { it in 1880..2100 }
            val rawImdb = row.getOrNull(imdbCol)?.trim().orEmpty()
            val imdbId = imdbIdRegex.find(rawImdb)?.value?.lowercase()
                ?: row.getOrNull(uriCol)?.let { imdbIdRegex.find(it)?.value?.lowercase() }
            val tmdbId = row.getOrNull(tmdbCol)?.trim()?.toIntOrNull()?.takeIf { it > 0 }

            val rawType = row.getOrNull(typeCol)?.trim().orEmpty()
            val mediaTypeHint = when {
                rawType.isNotBlank() -> mapMediaTypeHint(rawType, defaultMediaType)
                isLetterboxdCsv -> ImportMediaTypeHint.MOVIE
                else -> defaultMediaType
            }

            val rawRatingNum = row.getOrNull(ratingCol)?.trim()?.replace(",", ".")?.toDoubleOrNull()
            val normalizedRating = rawRatingNum?.takeIf { it > 0.0 }?.let { score ->
                when {
                    useHundredScale -> (score / 10.0).roundToInt().coerceIn(1, 10)
                    useFiveStarScale -> (score * 2.0).roundToInt().coerceIn(1, 10)
                    else -> score.roundToInt().coerceIn(1, 10)
                }
            }

            val rawStatus = row.getOrNull(statusCol)?.trim().orEmpty()
            val mappedList = when {
                rawStatus.isNotBlank() -> mapExternalStatus(rawStatus, inferredDefaultList)
                treatFiveStarsAsFavorite && normalizedRating == 10 && inferredDefaultList == LibraryListType.WATCHED -> {
                    LibraryListType.FAVORITES
                }
                else -> inferredDefaultList
            }

            parsed.add(
                ParsedImportEntry(
                    sourceKey = "csv_${idx}_${imdbId ?: tmdbId ?: normalizeTitleForMatching(rawTitle)}",
                    title = rawTitle,
                    alternativeTitles = altTitles,
                    year = year,
                    mediaTypeHint = mediaTypeHint,
                    targetList = mappedList,
                    userRating = normalizedRating,
                    isLiked = mappedList == LibraryListType.FAVORITES,
                    tmdbId = tmdbId,
                    imdbId = imdbId
                )
            )
        }

        return parsed
    }

    fun parseLetterboxdRss(
        xmlContent: String,
        treatFiveStarsAsFavorite: Boolean = false
    ): List<ParsedImportEntry> {
        val cleaned = xmlContent.removePrefix("\uFEFF")
        val itemRegex = Regex("""<item\b[^>]*>(.*?)</item>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val results = mutableListOf<ParsedImportEntry>()

        itemRegex.findAll(cleaned).forEachIndexed { idx, match ->
            val block = match.groupValues[1]
            val filmTitle = extractXmlTag(block, "letterboxd:filmTitle")
                ?.let(::unescapeXmlEntities)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: return@forEachIndexed

            val year = extractXmlTag(block, "letterboxd:filmYear")?.trim()?.toIntOrNull()
            val memberRating = extractXmlTag(block, "letterboxd:memberRating")?.trim()?.toDoubleOrNull()
            val rating10 = memberRating?.takeIf { it > 0.0 }?.let { (it * 2.0).roundToInt().coerceIn(1, 10) }
            val isLiked = extractXmlTag(block, "letterboxd:liked")?.trim().equals("Yes", ignoreCase = true)

            val tmdbMovieId = extractXmlTag(block, "tmdb:movieId")?.trim()?.toIntOrNull()
            val tmdbTvId = extractXmlTag(block, "tmdb:tvId")?.trim()?.toIntOrNull()

            val tmdbId = tmdbMovieId ?: tmdbTvId
            val mediaHint = if (tmdbTvId != null && tmdbMovieId == null) {
                ImportMediaTypeHint.SERIES
            } else {
                ImportMediaTypeHint.MOVIE
            }

            val targetList = if (isLiked || (treatFiveStarsAsFavorite && rating10 == 10)) {
                LibraryListType.FAVORITES
            } else {
                LibraryListType.WATCHED
            }

            results.add(
                ParsedImportEntry(
                    sourceKey = "lb_rss_${tmdbId ?: idx}_${normalizeTitleForMatching(filmTitle)}",
                    title = filmTitle,
                    year = year,
                    mediaTypeHint = mediaHint,
                    targetList = targetList,
                    userRating = rating10,
                    isLiked = isLiked,
                    tmdbId = tmdbId
                )
            )
        }

        return results
    }

    fun parseMyAnimeListXml(xmlContent: String): List<ParsedImportEntry> {
        val cleaned = xmlContent.removePrefix("\uFEFF")
        val animeBlockRegex = Regex("""<anime\b[^>]*>(.*?)</anime>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        val results = mutableListOf<ParsedImportEntry>()

        animeBlockRegex.findAll(cleaned).forEachIndexed { idx, match ->
            val block = match.groupValues[1]
            val title = extractXmlTag(block, "series_title")
                ?.let(::stripCdata)
                ?.let(::unescapeXmlEntities)
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: return@forEachIndexed

            val statusRaw = extractXmlTag(block, "my_status")?.let(::stripCdata)?.trim().orEmpty()
            val scoreRaw = extractXmlTag(block, "my_score")?.let(::stripCdata)?.trim()?.toIntOrNull()
            val seriesType = extractXmlTag(block, "series_type")?.let(::stripCdata)?.trim().orEmpty()
            val malId = extractXmlTag(block, "series_animedb_id")?.let(::stripCdata)?.trim().orEmpty()

            val targetList = mapExternalStatus(statusRaw, LibraryListType.WATCHED)
            val mediaHint = if (seriesType.equals("Movie", ignoreCase = true)) {
                ImportMediaTypeHint.ANIME_MOVIE
            } else {
                ImportMediaTypeHint.ANIME_SERIES
            }

            results.add(
                ParsedImportEntry(
                    sourceKey = "mal_xml_${malId.ifBlank { idx.toString() }}",
                    title = title,
                    mediaTypeHint = mediaHint,
                    targetList = targetList,
                    userRating = scoreRaw?.takeIf { it in 1..10 }
                )
            )
        }

        return results
    }

    fun parseJsonExport(
        jsonContent: String,
        defaultListType: LibraryListType = LibraryListType.WATCHED,
        defaultMediaType: ImportMediaTypeHint = ImportMediaTypeHint.AUTO
    ): List<ParsedImportEntry> {
        val root = runCatching { jsonParser.parseToJsonElement(jsonContent) }.getOrNull() ?: return emptyList()
        val entries = mutableListOf<ParsedImportEntry>()

        fun extractFromArray(array: JsonArray, containerTypeHint: ImportMediaTypeHint, containerListHint: LibraryListType) {
            array.forEachIndexed { idx, element ->
                val obj = element as? JsonObject ?: return@forEachIndexed

                // Skip manga entries in mixed Shikimori / MAL exports.
                val targetType = obj.stringField("target_type")
                if (targetType != null && targetType.equals("manga", ignoreCase = true)) {
                    return@forEachIndexed
                }

                val nestedMedia = (obj["movie"] as? JsonObject)
                    ?: (obj["show"] as? JsonObject)
                    ?: (obj["anime"] as? JsonObject)
                    ?: (obj["media"] as? JsonObject)
                    ?: obj

                val title = nestedMedia.stringField("title")
                    ?: nestedMedia.stringField("name")
                    ?: obj.stringField("target_title")
                    ?: obj.stringField("title")
                    ?: obj.stringField("name")
                    ?: return@forEachIndexed

                val altTitles = buildList {
                    val rus = nestedMedia.stringField("russian") ?: obj.stringField("russian")
                    if (!rus.isNullOrBlank() && !rus.equals(title, ignoreCase = true)) {
                        add(rus)
                    }
                }

                val year = nestedMedia.intField("year")
                    ?: obj.intField("year")
                    ?: nestedMedia.stringField("aired_on")?.substringBefore("-")?.toIntOrNull()
                val idsObj = (nestedMedia["ids"] as? JsonObject) ?: (obj["ids"] as? JsonObject)
                val tmdbId = idsObj?.intField("tmdb")
                    ?: nestedMedia.intField("tmdb_id")
                    ?: nestedMedia.intField("tmdbId")
                    ?: obj.intField("tmdb_id")
                    ?: obj.intField("tmdbId")
                val rawImdb = idsObj?.stringField("imdb")
                    ?: nestedMedia.stringField("imdb_id")
                    ?: nestedMedia.stringField("imdbId")
                    ?: obj.stringField("imdb_id")
                    ?: obj.stringField("imdbId")
                val imdbId = rawImdb?.let { imdbIdRegex.find(it)?.value?.lowercase() }

                val typeRaw = obj.stringField("type")
                    ?: nestedMedia.stringField("type")
                    ?: nestedMedia.stringField("kind")
                val isShikimoriEntry = obj.containsKey("target_title") || obj.containsKey("target_id")
                val mediaHint = when {
                    obj.containsKey("movie") -> {
                        if (containerTypeHint == ImportMediaTypeHint.ANIME_SERIES ||
                            containerTypeHint == ImportMediaTypeHint.ANIME_MOVIE
                        ) {
                            ImportMediaTypeHint.ANIME_MOVIE
                        } else {
                            ImportMediaTypeHint.MOVIE
                        }
                    }
                    obj.containsKey("anime") -> {
                        if (typeRaw.equals("movie", ignoreCase = true)) ImportMediaTypeHint.ANIME_MOVIE
                        else ImportMediaTypeHint.ANIME_SERIES
                    }
                    obj.containsKey("show") -> when (containerTypeHint) {
                        ImportMediaTypeHint.ANIME_SERIES, ImportMediaTypeHint.ANIME_MOVIE -> {
                            if (typeRaw.equals("movie", ignoreCase = true)) ImportMediaTypeHint.ANIME_MOVIE
                            else ImportMediaTypeHint.ANIME_SERIES
                        }
                        else -> ImportMediaTypeHint.SERIES
                    }
                    isShikimoriEntry -> {
                        if (typeRaw.equals("movie", ignoreCase = true)) ImportMediaTypeHint.ANIME_MOVIE
                        else ImportMediaTypeHint.ANIME_SERIES
                    }
                    !typeRaw.isNullOrBlank() -> mapMediaTypeHint(typeRaw, containerTypeHint)
                    else -> containerTypeHint
                }

                val statusRaw = obj.stringField("status") ?: obj.stringField("list") ?: obj.stringField("listType")
                val targetList = if (!statusRaw.isNullOrBlank()) {
                    mapExternalStatus(statusRaw, containerListHint)
                } else {
                    containerListHint
                }

                val ratingDouble = obj.doubleField("rating")
                    ?: obj.doubleField("user_rating")
                    ?: obj.doubleField("score")
                val rating10 = ratingDouble?.takeIf { it > 0.0 }?.let { score ->
                    when {
                        score > 10.0 -> (score / 10.0).roundToInt().coerceIn(1, 10)
                        else -> score.roundToInt().coerceIn(1, 10)
                    }
                }

                val shikiId = obj.intField("target_id")
                entries.add(
                    ParsedImportEntry(
                        sourceKey = "json_${entries.size}_${tmdbId ?: imdbId ?: shikiId ?: normalizeTitleForMatching(title)}",
                        title = title.trim(),
                        alternativeTitles = altTitles,
                        year = year?.takeIf { it in 1880..2100 },
                        mediaTypeHint = mediaHint,
                        targetList = targetList,
                        userRating = rating10,
                        isLiked = targetList == LibraryListType.FAVORITES,
                        tmdbId = tmdbId?.takeIf { it > 0 },
                        imdbId = imdbId
                    )
                )
            }
        }

        fun walkObject(obj: JsonObject, inheritedType: ImportMediaTypeHint, inheritedList: LibraryListType) {
            obj.entries.forEach { (key, value) ->
                val lowerKey = key.lowercase()
                val typeHint = when {
                    "anime" in lowerKey -> ImportMediaTypeHint.ANIME_SERIES
                    "movie" in lowerKey -> {
                        if (inheritedType == ImportMediaTypeHint.ANIME_SERIES ||
                            inheritedType == ImportMediaTypeHint.ANIME_MOVIE
                        ) {
                            ImportMediaTypeHint.ANIME_MOVIE
                        } else {
                            ImportMediaTypeHint.MOVIE
                        }
                    }
                    "show" in lowerKey || "series" in lowerKey || "tv" in lowerKey -> {
                        if (inheritedType == ImportMediaTypeHint.ANIME_SERIES ||
                            inheritedType == ImportMediaTypeHint.ANIME_MOVIE
                        ) {
                            inheritedType
                        } else {
                            ImportMediaTypeHint.SERIES
                        }
                    }
                    else -> inheritedType
                }
                val listHint = inferListTypeFromFileName(lowerKey, inheritedList)
                when (value) {
                    is JsonArray -> extractFromArray(value, typeHint, listHint)
                    is JsonObject -> walkObject(value, typeHint, listHint)
                    else -> Unit
                }
            }
        }

        when (root) {
            is JsonArray -> extractFromArray(root, defaultMediaType, defaultListType)
            is JsonObject -> walkObject(root, defaultMediaType, defaultListType)
            else -> Unit
        }

        return entries
    }

    fun parsePlainTextList(
        rawText: String,
        defaultListType: LibraryListType = LibraryListType.WATCHED,
        defaultMediaType: ImportMediaTypeHint = ImportMediaTypeHint.AUTO
    ): List<ParsedImportEntry> {
        val entries = mutableListOf<ParsedImportEntry>()

        rawText.removePrefix("\uFEFF")
            .lineSequence()
            .forEachIndexed { idx, rawLine ->
                var line = rawLine.trim()
                if (line.isBlank() || line.startsWith("//")) return@forEachIndexed
                if (line.startsWith("#") && !leadingBulletRegex.containsMatchIn(line)) return@forEachIndexed
                line = leadingBulletRegex.replace(line, "").trim()
                if (line.isBlank()) return@forEachIndexed

                var rating: Int? = null
                trailingRating10Regex.find(line)?.let { m ->
                    val parsed = m.groupValues[1].replace(",", ".").toDoubleOrNull()
                    if (parsed != null && parsed in 1.0..10.0) {
                        rating = parsed.roundToInt().coerceIn(1, 10)
                        line = line.removeRange(m.range).trim()
                    }
                }
                if (rating == null) {
                    trailingRating5Regex.find(line)?.let { m ->
                        val parsed = m.groupValues[1].replace(",", ".").toDoubleOrNull()
                        if (parsed != null && parsed in 0.5..5.0) {
                            rating = (parsed * 2.0).roundToInt().coerceIn(1, 10)
                            line = line.removeRange(m.range).trim()
                        }
                    }
                }
                if (rating == null) {
                    trailingStarOnlyRegex.find(line)?.let { m ->
                        val parsed = m.groupValues[1].replace(",", ".").toDoubleOrNull()
                        if (parsed != null && parsed > 0.0) {
                            rating = if (parsed <= 5.0 && parsed % 1.0 != 0.0) {
                                (parsed * 2.0).roundToInt().coerceIn(1, 10)
                            } else {
                                parsed.roundToInt().coerceIn(1, 10)
                            }
                            line = line.removeRange(m.range).trim()
                        }
                    }
                }

                var year: Int? = null
                trailingYearParenRegex.find(line)?.let { m ->
                    year = m.groupValues[1].toIntOrNull()
                    line = line.removeRange(m.range).trim()
                }
                if (year == null) {
                    trailingYearDashRegex.find(line)?.let { m ->
                        year = m.groupValues[1].toIntOrNull()
                        line = line.removeRange(m.range).trim()
                    }
                }

                val imdbId = imdbIdRegex.find(line)?.value?.lowercase()
                if (imdbId != null) {
                    line = line.replace(imdbId, "", ignoreCase = true).trim(' ', '-', '(', ')', ',')
                }

                val cleanTitle = line.trim().trim('"')
                val hasValidTitle = cleanTitle.length >= 2 ||
                    (cleanTitle.length == 1 && cleanTitle[0].isLetterOrDigit())
                if (!hasValidTitle && imdbId == null) return@forEachIndexed

                entries.add(
                    ParsedImportEntry(
                        sourceKey = "txt_${idx}_${imdbId ?: normalizeTitleForMatching(cleanTitle)}",
                        title = cleanTitle.ifBlank { imdbId.orEmpty() },
                        year = year,
                        mediaTypeHint = defaultMediaType,
                        targetList = defaultListType,
                        userRating = rating,
                        isLiked = defaultListType == LibraryListType.FAVORITES,
                        imdbId = imdbId
                    )
                )
            }

        return entries
    }

    fun finalizeBatch(
        source: ImportSource,
        sourceLabel: String,
        rawEntries: List<ParsedImportEntry>
    ): ParsedSourceBatch {
        val deduplicated = deduplicateParsedEntries(rawEntries)
        return ParsedSourceBatch(
            source = source,
            sourceLabel = sourceLabel,
            entries = deduplicated,
            totalDiscoveredCount = deduplicated.size,
            wasTruncatedToCap = false
        )
    }

    fun extractAnthologyFallbackQueries(title: String): List<String> {
        val trimmed = title.trim()
        val parts = mutableListOf<String>()
        val dashSplit = Regex("""\s+[-–—]\s+""").split(trimmed)
        if (dashSplit.size >= 2) {
            parts.addAll(dashSplit.map { it.trim() })
            dashSplit.forEach { segment ->
                if (segment.contains(":")) {
                    parts.add(segment.substringBefore(":").trim())
                    parts.add(segment.substringAfter(":").trim())
                }
            }
        } else if (trimmed.contains(":")) {
            parts.add(trimmed.substringBefore(":").trim())
            parts.add(trimmed.substringAfter(":").trim())
        }
        return parts
            .filter { it.length >= 3 && !it.equals(trimmed, ignoreCase = true) }
            .distinctBy { it.lowercase() }
    }

    fun deduplicateParsedEntries(entries: List<ParsedImportEntry>): List<ParsedImportEntry> {
        val merged = linkedMapOf<String, ParsedImportEntry>()
        for (entry in entries) {
            val dedupKey = when {
                entry.tmdbId != null -> "tmdb_${entry.mediaTypeHint.name}_${entry.tmdbId}"
                entry.imdbId != null -> "imdb_${entry.imdbId}"
                else -> "title_${normalizeTitleForMatching(entry.title)}_${entry.year ?: 0}_${entry.mediaTypeHint.name}"
            }
            val existing = merged[dedupKey]
            if (existing == null) {
                merged[dedupKey] = entry
            } else {
                val bestList = if (entry.targetList.importPriority() > existing.targetList.importPriority()) {
                    entry.targetList
                } else {
                    existing.targetList
                }
                val bestRating = listOfNotNull(existing.userRating, entry.userRating).maxOrNull()
                merged[dedupKey] = existing.copy(
                    alternativeTitles = (existing.alternativeTitles + entry.alternativeTitles).distinct(),
                    year = existing.year ?: entry.year,
                    targetList = bestList,
                    userRating = bestRating,
                    isLiked = existing.isLiked || entry.isLiked,
                    tmdbId = existing.tmdbId ?: entry.tmdbId,
                    imdbId = existing.imdbId ?: entry.imdbId
                )
            }
        }
        return merged.values.toList()
    }

    fun mapExternalStatus(rawStatus: String, fallback: LibraryListType): LibraryListType {
        val normalized = rawStatus.lowercase().trim().replace("_", " ").replace("-", " ")
        return when {
            normalized in setOf("favorite", "favorites", "favourite", "favourites", "liked", "loved") -> {
                LibraryListType.FAVORITES
            }
            normalized in setOf(
                "watching", "currently watching", "current", "in progress",
                "planning", "plan to watch", "plantowatch", "ptw", "watchlist",
                "want to watch", "to watch", "paused", "on hold", "onhold", "hold", "planned"
            ) -> LibraryListType.PLAN_TO_WATCH
            normalized in setOf(
                "completed", "watched", "repeating", "rewatching",
                "seen", "finished", "complete"
            ) -> LibraryListType.WATCHED
            normalized in setOf("dropped", "abandoned", "dnf", "did not finish", "notinteresting", "not interesting") -> {
                LibraryListType.DROPPED
            }
            "favor" in normalized || "favour" in normalized || "like" in normalized -> LibraryListType.FAVORITES
            "drop" in normalized || "notinterest" in normalized -> LibraryListType.DROPPED
            "rewatch" in normalized || "repeat" in normalized || "watched" in normalized ||
                "complet" in normalized || "finish" in normalized -> LibraryListType.WATCHED
            "watching" in normalized || "current" in normalized || "progress" in normalized ||
                "plan" in normalized || "watchlist" in normalized || "hold" in normalized ||
                "pause" in normalized -> LibraryListType.PLAN_TO_WATCH
            else -> fallback
        }
    }

    fun mapMediaTypeHint(rawType: String, fallback: ImportMediaTypeHint): ImportMediaTypeHint {
        val normalized = rawType.lowercase().trim()
        return when {
            "anime" in normalized && "movie" in normalized -> ImportMediaTypeHint.ANIME_MOVIE
            "anime" in normalized -> ImportMediaTypeHint.ANIME_SERIES
            normalized in setOf("movie", "film", "tvmovie", "short", "video", "feature") -> ImportMediaTypeHint.MOVIE
            normalized in setOf("tv", "tvseries", "tvminiseries", "series", "show", "tvspecial", "serial", "miniseries") -> {
                ImportMediaTypeHint.SERIES
            }
            "series" in normalized || "show" in normalized || "tv" in normalized -> ImportMediaTypeHint.SERIES
            "movie" in normalized || "film" in normalized -> ImportMediaTypeHint.MOVIE
            else -> fallback
        }
    }

    fun normalizeTitleForMatching(raw: String): String {
        val replaced = raw.lowercase().replace("&", " and ")
        val sb = StringBuilder(replaced.length)
        var lastWasSpace = true
        for (ch in replaced) {
            if (ch.isLetterOrDigit()) {
                sb.append(ch)
                lastWasSpace = false
            } else if (!lastWasSpace) {
                sb.append(' ')
                lastWasSpace = true
            }
        }
        return sb.toString().trim()
    }

    fun stripAnimeSeasonSuffix(title: String): String {
        var stripped = animeSeasonSuffixRegex.replace(title.trim(), "").trim(' ', '.', ':', '-', '–', '—')
        // Also handle glued season numbers like "Rotten2" -> "Rotten" when used as fallback query.
        if (stripped.length >= 4 && stripped.last() in '2'..'9' && stripped[stripped.lastIndex - 1].isLetter()) {
            stripped = stripped.dropLast(1).trim()
        }
        return stripped.ifBlank { title.trim() }
    }

    internal fun parseRfc4180Csv(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var currentRow = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        val length = input.length

        while (i < length) {
            val ch = input[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < length && input[i + 1] == '"') {
                        field.append('"')
                        i += 2
                        continue
                    } else {
                        inQuotes = false
                    }
                } else {
                    field.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> if (field.isEmpty()) inQuotes = true else field.append('"')
                    ',' -> {
                        currentRow.add(field.toString())
                        field.clear()
                    }
                    '\r' -> {
                        if (i + 1 < length && input[i + 1] == '\n') i++
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    '\n' -> {
                        currentRow.add(field.toString())
                        field.clear()
                        rows.add(currentRow)
                        currentRow = mutableListOf()
                    }
                    else -> field.append(ch)
                }
            }
            i++
        }

        if (field.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(field.toString())
            rows.add(currentRow)
        }
        return rows
    }

    private fun looksLikeCsv(text: String): Boolean {
        val firstNonEmptyLines = text.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.take(6).toList()
        if (firstNonEmptyLines.size < 2) return false
        return firstNonEmptyLines.any { line ->
            val lower = line.lowercase()
            line.count { it == ',' } >= 2 && (
                lower.contains("title") ||
                    lower.contains("name,year") ||
                    lower.contains("const,") ||
                    lower.contains("letterboxd")
                )
        }
    }

    private fun findBestHeaderRowIndex(rows: List<List<String>>): Int {
        val knownHeaderTokens = setOf(
            "title", "name", "year", "const", "letterboxduri", "yourrating",
            "rating", "titletype", "status", "tmdbid", "imdbid", "position"
        )
        var bestIdx = 0
        var bestScore = -1
        val scanLimit = minOf(rows.size, 10)
        for (i in 0 until scanLimit) {
            val normalized = rows[i].map(::normalizeHeader)
            val score = normalized.count { it in knownHeaderTokens }
            if (score > bestScore && score >= 2) {
                bestScore = score
                bestIdx = i
            }
        }
        return bestIdx
    }

    private fun normalizeHeader(raw: String): String {
        return raw.lowercase().replace(Regex("""[^a-z0-9]"""), "")
    }

    private fun findHeaderIndex(headers: List<String>, candidates: List<String>): Int {
        for (candidate in candidates) {
            val idx = headers.indexOf(candidate)
            if (idx >= 0) return idx
        }
        return -1
    }

    private fun inferListTypeFromFileName(lowerName: String, fallback: LibraryListType): LibraryListType {
        return when {
            "watchlist" in lowerName || "planning" in lowerName || "ptw" in lowerName -> LibraryListType.PLAN_TO_WATCH
            "like" in lowerName || "favor" in lowerName || "favour" in lowerName -> LibraryListType.FAVORITES
            "drop" in lowerName -> LibraryListType.DROPPED
            "watched" in lowerName || "rating" in lowerName || "review" in lowerName || "diary" in lowerName -> LibraryListType.WATCHED
            else -> fallback
        }
    }

    private fun extractXmlTag(block: String, tagName: String): String? {
        val escapedTag = Regex.escape(tagName)
        val regex = Regex("""<$escapedTag\b[^>]*>(.*?)</$escapedTag>""", setOf(RegexOption.DOT_MATCHES_ALL, RegexOption.IGNORE_CASE))
        return regex.find(block)?.groupValues?.getOrNull(1)
    }

    private fun stripCdata(value: String): String {
        val trimmed = value.trim()
        return if (trimmed.startsWith("<![CDATA[") && trimmed.endsWith("]]>")) {
            trimmed.removePrefix("<![CDATA[").removeSuffix("]]>")
        } else {
            trimmed
        }
    }

    private fun unescapeXmlEntities(value: String): String {
        var result = Regex("""&#[xX]([0-9a-fA-F]+);""").replace(value) { match ->
            match.groupValues[1].toIntOrNull(16)?.let(::codePointToString) ?: match.value
        }
        result = Regex("""&#(\d+);""").replace(result) { match ->
            match.groupValues[1].toIntOrNull()?.let(::codePointToString) ?: match.value
        }
        return result
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&apos;", "'")
            .replace("&amp;", "&")
    }

    private fun codePointToString(codePoint: Int): String? {
        return when {
            codePoint in 0x0001..0xD7FF || codePoint in 0xE000..0xFFFF -> {
                Char(codePoint).toString()
            }
            codePoint in 0x10000..0x10FFFF -> {
                val offset = codePoint - 0x10000
                val high = Char(0xD800 + (offset ushr 10))
                val low = Char(0xDC00 + (offset and 0x3FF))
                charArrayOf(high, low).concatToString()
            }
            else -> null
        }
    }

    private fun JsonObject.stringField(key: String): String? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.contentOrNull?.takeIf { it.isNotBlank() && it != "null" }
    }

    private fun JsonObject.intField(key: String): Int? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.intOrNull ?: primitive.contentOrNull?.toIntOrNull()
    }

    private fun JsonObject.doubleField(key: String): Double? {
        val primitive = this[key] as? JsonPrimitive ?: return null
        return primitive.doubleOrNull ?: primitive.contentOrNull?.toDoubleOrNull()
    }
}
