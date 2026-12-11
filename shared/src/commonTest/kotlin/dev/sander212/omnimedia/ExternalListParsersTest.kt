package dev.sander212.omnimedia

import dev.sander212.omnimedia.features.importer.domain.model.ImportMediaTypeHint
import dev.sander212.omnimedia.features.importer.domain.model.ImportSource
import dev.sander212.omnimedia.features.importer.domain.parser.ExternalListParsers
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ExternalListParsersTest {

    @Test
    fun parsesLetterboxdRatingsCsvWithQuotedCommasAndFiveStarFavorites() {
        val csv = """
            Date,Name,Year,Letterboxd URI,Rating
            2025-02-14,"Everything Everywhere All at Once",2022,https://boxd.it/123,5
            2025-02-10,"The Good, the Bad and the Ugly",1966,https://boxd.it/456,4.5
            2025-01-01,Dune: Part Two,2024,https://boxd.it/789,3.5
        """.trimIndent()

        val batch = ExternalListParsers.parseImportedFile(
            fileName = "ratings.csv",
            rawContent = csv,
            sourceHint = ImportSource.LETTERBOXD,
            treatFiveStarsAsFavorite = true
        )

        assertEquals(3, batch.entries.size)
        assertEquals("Everything Everywhere All at Once", batch.entries[0].title)
        assertEquals(2022, batch.entries[0].year)
        assertEquals(10, batch.entries[0].userRating)
        assertEquals(LibraryListType.FAVORITES, batch.entries[0].targetList)
        assertEquals(ImportMediaTypeHint.MOVIE, batch.entries[0].mediaTypeHint)

        assertEquals("The Good, the Bad and the Ugly", batch.entries[1].title)
        assertEquals(1966, batch.entries[1].year)
        assertEquals(9, batch.entries[1].userRating)
        assertEquals(LibraryListType.WATCHED, batch.entries[1].targetList)

        assertEquals(7, batch.entries[2].userRating)
    }

    @Test
    fun parsesLetterboxdWatchlistAndCustomListWithPreambleRows() {
        val customListCsv = """
            Letterboxd list export v7
            Date,Name,Tags,URL,Description
            2025-01-01,Sci-Fi Gems,,https://boxd.it/list,My list

            Position,Name,Year,URL,Description
            1,Arrival,2016,https://boxd.it/a,"Great film"
            2,Blade Runner 2049,2017,https://boxd.it/b,""
        """.trimIndent()

        val batch = ExternalListParsers.parseImportedFile(
            fileName = "watchlist.csv",
            rawContent = customListCsv,
            sourceHint = ImportSource.LETTERBOXD
        )

        assertEquals(2, batch.entries.size)
        assertEquals("Arrival", batch.entries[0].title)
        assertEquals(2016, batch.entries[0].year)
        assertEquals(LibraryListType.PLAN_TO_WATCH, batch.entries[0].targetList)
        assertEquals("Blade Runner 2049", batch.entries[1].title)
    }

    @Test
    fun parsesLetterboxdRssWithTmdbIdsAndEntities() {
        val rss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:letterboxd="https://letterboxd.com" xmlns:tmdb="https://themoviedb.org">
              <channel>
                <item>
                  <letterboxd:filmTitle>Pan&#39;s Labyrinth &amp; Friends</letterboxd:filmTitle>
                  <letterboxd:filmYear>2006</letterboxd:filmYear>
                  <letterboxd:memberRating>4.5</letterboxd:memberRating>
                  <letterboxd:liked>Yes</letterboxd:liked>
                  <tmdb:movieId>1417</tmdb:movieId>
                </item>
                <item>
                  <letterboxd:filmTitle>Chernobyl</letterboxd:filmTitle>
                  <letterboxd:filmYear>2019</letterboxd:filmYear>
                  <letterboxd:memberRating>5.0</letterboxd:memberRating>
                  <letterboxd:liked>No</letterboxd:liked>
                  <tmdb:tvId>87108</tmdb:tvId>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val entries = ExternalListParsers.parseLetterboxdRss(rss, treatFiveStarsAsFavorite = false)

        assertEquals(2, entries.size)
        assertEquals("Pan's Labyrinth & Friends", entries[0].title)
        assertEquals(1417, entries[0].tmdbId)
        assertEquals(9, entries[0].userRating)
        assertEquals(LibraryListType.FAVORITES, entries[0].targetList)
        assertEquals(ImportMediaTypeHint.MOVIE, entries[0].mediaTypeHint)

        assertEquals("Chernobyl", entries[1].title)
        assertEquals(87108, entries[1].tmdbId)
        assertEquals(10, entries[1].userRating)
        assertEquals(LibraryListType.WATCHED, entries[1].targetList)
        assertEquals(ImportMediaTypeHint.SERIES, entries[1].mediaTypeHint)
    }

    @Test
    fun parsesImdbCsvKeepingTenPointScaleAndImdbIds() {
        val imdbCsv = "\uFEFFConst,Your Rating,Date Rated,Title,URL,Title Type,IMDb Rating,Runtime (mins),Year\n" +
            "tt1375666,9,2024-05-01,Inception,https://www.imdb.com/title/tt1375666/,movie,8.8,148,2010\n" +
            "tt0903747,10,2024-05-02,Breaking Bad,https://www.imdb.com/title/tt0903747/,tvSeries,9.5,49,2008"

        val batch = ExternalListParsers.parseImportedFile(
            fileName = "ratings.csv",
            rawContent = imdbCsv,
            sourceHint = ImportSource.IMDB_FILE
        )

        assertEquals(2, batch.entries.size)
        assertEquals("tt1375666", batch.entries[0].imdbId)
        assertEquals(9, batch.entries[0].userRating)
        assertEquals(ImportMediaTypeHint.MOVIE, batch.entries[0].mediaTypeHint)

        assertEquals("tt0903747", batch.entries[1].imdbId)
        assertEquals(10, batch.entries[1].userRating)
        assertEquals(ImportMediaTypeHint.SERIES, batch.entries[1].mediaTypeHint)
    }

    @Test
    fun parsesMyAnimeListXmlExport() {
        val malXml = """
            <?xml version="1.0" encoding="UTF-8"?>
            <myanimelist>
              <anime>
                <series_animedb_id>16498</series_animedb_id>
                <series_title><![CDATA[Shingeki no Kyojin]]></series_title>
                <series_type>TV</series_type>
                <my_score>10</my_score>
                <my_status>Completed</my_status>
              </anime>
              <anime>
                <series_animedb_id>199</series_animedb_id>
                <series_title><![CDATA[Sen to Chihiro no Kamikakushi]]></series_title>
                <series_type>Movie</series_type>
                <my_score>0</my_score>
                <my_status>Plan to Watch</my_status>
              </anime>
              <anime>
                <series_animedb_id>111</series_animedb_id>
                <series_title>Some Dropped Show</series_title>
                <series_type>TV</series_type>
                <my_score>4</my_score>
                <my_status>Dropped</my_status>
              </anime>
            </myanimelist>
        """.trimIndent()

        val batch = ExternalListParsers.parseImportedFile(
            fileName = "animelist.xml",
            rawContent = malXml,
            sourceHint = ImportSource.MYANIMELIST
        )

        assertEquals(3, batch.entries.size)
        assertEquals("Shingeki no Kyojin", batch.entries[0].title)
        assertEquals(10, batch.entries[0].userRating)
        assertEquals(LibraryListType.WATCHED, batch.entries[0].targetList)
        assertEquals(ImportMediaTypeHint.ANIME_SERIES, batch.entries[0].mediaTypeHint)

        assertEquals(null, batch.entries[1].userRating)
        assertEquals(LibraryListType.PLAN_TO_WATCH, batch.entries[1].targetList)
        assertEquals(ImportMediaTypeHint.ANIME_MOVIE, batch.entries[1].mediaTypeHint)

        assertEquals(LibraryListType.DROPPED, batch.entries[2].targetList)
        assertEquals(4, batch.entries[2].userRating)
    }

    @Test
    fun parsesSimklTraktJsonExport() {
        val json = """
            {
              "movies": [
                {
                  "status": "completed",
                  "rating": 9,
                  "movie": {
                    "title": "Interstellar",
                    "year": 2014,
                    "ids": { "tmdb": 157336, "imdb": "tt0816692" }
                  }
                }
              ],
              "anime": [
                {
                  "status": "plantowatch",
                  "anime": {
                    "title": "Frieren: Beyond Journey's End",
                    "year": 2023,
                    "ids": { "tmdb": 209867 }
                  }
                }
              ]
            }
        """.trimIndent()

        val batch = ExternalListParsers.parseImportedFile(
            fileName = "simkl_export.json",
            rawContent = json,
            sourceHint = ImportSource.IMDB_FILE
        )

        assertEquals(2, batch.entries.size)
        assertEquals("Interstellar", batch.entries[0].title)
        assertEquals(157336, batch.entries[0].tmdbId)
        assertEquals("tt0816692", batch.entries[0].imdbId)
        assertEquals(9, batch.entries[0].userRating)
        assertEquals(ImportMediaTypeHint.MOVIE, batch.entries[0].mediaTypeHint)

        assertEquals("Frieren: Beyond Journey's End", batch.entries[1].title)
        assertEquals(209867, batch.entries[1].tmdbId)
        assertEquals(LibraryListType.PLAN_TO_WATCH, batch.entries[1].targetList)
        assertEquals(ImportMediaTypeHint.ANIME_SERIES, batch.entries[1].mediaTypeHint)
    }

    @Test
    fun parsesPlainTextCopiedListsAndStripsAnimeSeasons() {
        val pasted = """
            # My watchlist
            1. Inception (2010) 9/10
            - Breaking Bad - 2008
            • Spirited Away [2001] 4.5/5
            [x] Dune (2021) ★ 8
        """.trimIndent()

        val entries = ExternalListParsers.parsePlainTextList(
            rawText = pasted,
            defaultListType = LibraryListType.PLAN_TO_WATCH,
            defaultMediaType = ImportMediaTypeHint.AUTO
        )

        assertEquals(4, entries.size)
        assertEquals("Inception", entries[0].title)
        assertEquals(2010, entries[0].year)
        assertEquals(9, entries[0].userRating)
        assertEquals(LibraryListType.PLAN_TO_WATCH, entries[0].targetList)

        assertEquals("Breaking Bad", entries[1].title)
        assertEquals(2008, entries[1].year)

        assertEquals("Spirited Away", entries[2].title)
        assertEquals(2001, entries[2].year)
        assertEquals(9, entries[2].userRating)

        assertEquals("Dune", entries[3].title)
        assertEquals(2021, entries[3].year)
        assertEquals(8, entries[3].userRating)

        assertEquals(
            "Attack on Titan",
            ExternalListParsers.stripAnimeSeasonSuffix("Attack on Titan Season 3 Part 2")
        )
        assertEquals(
            "Jujutsu Kaisen",
            ExternalListParsers.stripAnimeSeasonSuffix("Jujutsu Kaisen 2nd Season")
        )
        assertEquals(
            "Berserk",
            ExternalListParsers.stripAnimeSeasonSuffix("Berserk 2")
        )
        assertEquals(
            "Yaoguai Mingdan",
            ExternalListParsers.stripAnimeSeasonSuffix("Yaoguai Mingdan 2")
        )
        assertEquals(
            "Aishen Qiaokeli-ING",
            ExternalListParsers.stripAnimeSeasonSuffix("Aishen Qiaokeli-ING... II")
        )
        assertTrue(ExternalListParsers.normalizeTitleForMatching("Spider-Man: No Way Home") == "spider man no way home")
    }

    @Test
    fun parsesShikimoriJsonExportAndSkipsManga() {
        val shikiJson = """
            [
              {
                "target_title": "Fullmetal Alchemist: Brotherhood",
                "target_id": 5114,
                "target_type": "Anime",
                "status": "completed",
                "score": 10
              },
              {
                "target_title": "Berserk",
                "target_id": 2,
                "target_type": "Manga",
                "status": "completed",
                "score": 10
              },
              {
                "target_title": "Steins;Gate",
                "target_id": 9253,
                "status": "planned",
                "score": 0
              }
            ]
        """.trimIndent()

        val batch = ExternalListParsers.parseImportedFile(
            fileName = "shikimori_animes.json",
            rawContent = shikiJson,
            sourceHint = ImportSource.SHIKIMORI
        )

        assertEquals(2, batch.entries.size)
        assertEquals("Fullmetal Alchemist: Brotherhood", batch.entries[0].title)
        assertEquals(ImportMediaTypeHint.ANIME_SERIES, batch.entries[0].mediaTypeHint)
        assertEquals(LibraryListType.WATCHED, batch.entries[0].targetList)
        assertEquals(10, batch.entries[0].userRating)

        assertEquals("Steins;Gate", batch.entries[1].title)
        assertEquals(LibraryListType.PLAN_TO_WATCH, batch.entries[1].targetList)
        assertEquals(null, batch.entries[1].userRating)
    }

    @Test
    fun preservesAllEntriesOver500WithoutCapAndExtractsAnthologyFallbacks() {
        val rows = buildString {
            appendLine("Date,Name,Year,Letterboxd URI")
            for (i in 1..550) {
                appendLine("2025-01-01,Movie Title $i,${1950 + (i % 75)},https://boxd.it/$i")
            }
        }

        val batch = ExternalListParsers.parseImportedFile(
            fileName = "watched.csv",
            rawContent = rows,
            sourceHint = ImportSource.LETTERBOXD
        )

        assertEquals(550, batch.entries.size)
        assertEquals(false, batch.wasTruncatedToCap)

        val edGeinFallbacks = ExternalListParsers.extractAnthologyFallbackQueries("Monster: The Ed Gein Story")
        assertTrue(edGeinFallbacks.contains("Monster"))
        assertTrue(edGeinFallbacks.contains("The Ed Gein Story"))

        val dahmerFallbacks = ExternalListParsers.extractAnthologyFallbackQueries("DAHMER - Monster: The Jeffrey Dahmer Story")
        assertTrue(dahmerFallbacks.contains("DAHMER"))
        assertTrue(dahmerFallbacks.contains("Monster"))

        assertEquals(
            "The Angel Next Door Spoils Me Rotten",
            ExternalListParsers.stripAnimeSeasonSuffix("The Angel Next Door Spoils Me Rotten2")
        )
    }

    @Test
    fun mapsWatchingAndCurrentStatusesToPlanToWatchAcrossAllSources() {
        // AniList, Shikimori, MAL XML, Simkl/Trakt active watching statuses -> PLAN_TO_WATCH
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("CURRENT", LibraryListType.WATCHED))
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("Watching", LibraryListType.WATCHED))
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("watching", LibraryListType.WATCHED))
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("currently_watching", LibraryListType.WATCHED))
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("in_progress", LibraryListType.WATCHED))
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("PAUSED", LibraryListType.WATCHED))
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("On-Hold", LibraryListType.WATCHED))
        assertEquals(LibraryListType.PLAN_TO_WATCH, ExternalListParsers.mapExternalStatus("PLANNING", LibraryListType.WATCHED))

        // Completed / Rewatching / Watched -> WATCHED
        assertEquals(LibraryListType.WATCHED, ExternalListParsers.mapExternalStatus("COMPLETED", LibraryListType.PLAN_TO_WATCH))
        assertEquals(LibraryListType.WATCHED, ExternalListParsers.mapExternalStatus("completed", LibraryListType.PLAN_TO_WATCH))
        assertEquals(LibraryListType.WATCHED, ExternalListParsers.mapExternalStatus("watched", LibraryListType.PLAN_TO_WATCH))
        assertEquals(LibraryListType.WATCHED, ExternalListParsers.mapExternalStatus("REPEATING", LibraryListType.PLAN_TO_WATCH))
        assertEquals(LibraryListType.WATCHED, ExternalListParsers.mapExternalStatus("rewatching", LibraryListType.PLAN_TO_WATCH))

        // Dropped -> DROPPED
        assertEquals(LibraryListType.DROPPED, ExternalListParsers.mapExternalStatus("DROPPED", LibraryListType.WATCHED))
        assertEquals(LibraryListType.DROPPED, ExternalListParsers.mapExternalStatus("notinteresting", LibraryListType.WATCHED))
    }

    @Test
    fun handlesParserEdgeCasesFromProductionAudit() {
        // 1 & 6: #1 numbered list entries and 1-char valid titles (M, X, 9) are preserved while # comments are skipped
        val plain = """
            # Watchlist comment
            #1 Inception (2010)
            M (1931)
            X (2022)
            9 (2009)
            -
        """.trimIndent()
        val plainEntries = ExternalListParsers.parsePlainTextList(plain)
        assertEquals(listOf("Inception", "M", "X", "9"), plainEntries.map { it.title })

        // 2 & 3: Mid-field quote in unquoted CSV doesn't corrupt subsequent rows; 1-10 CSV integer ratings <= 5 aren't doubled
        val csv = """
            Title,Year,Rating
            12" Remix Doc,2021,4
            Low Rated Film,2022,5
        """.trimIndent()
        val csvEntries = ExternalListParsers.parseCsvExport(csv, fileName = "custom.csv", sourceHint = ImportSource.IMDB_FILE)
        assertEquals(2, csvEntries.size)
        assertEquals("12\" Remix Doc", csvEntries[0].title)
        assertEquals(4, csvEntries[0].userRating)
        assertEquals(5, csvEntries[1].userRating)

        // 4: Simkl JSON anime array with nested "show" object keeps ANIME_SERIES hint
        val simklAnimeJson = """
            {
              "anime": [
                {
                  "status": "completed",
                  "show": { "title": "Steins;Gate", "year": 2011, "ids": { "tmdb": 42509 } }
                }
              ]
            }
        """.trimIndent()
        val simklEntries = ExternalListParsers.parseJsonExport(simklAnimeJson)
        assertEquals(1, simklEntries.size)
        assertEquals("Steins;Gate", simklEntries[0].title)
        assertEquals(ImportMediaTypeHint.ANIME_SERIES, simklEntries[0].mediaTypeHint)

        // 5: XML hex entities and &amp;lt; (double-escaped) decode properly without double-unescaping
        val rssXml = """
            <rss><channel><item>
              <letterboxd:filmTitle>It&#x2019;s A &amp;lt;Test&amp;gt;</letterboxd:filmTitle>
              <letterboxd:filmYear>2023</letterboxd:filmYear>
            </item></channel></rss>
        """.trimIndent()
        val rssEntries = ExternalListParsers.parseLetterboxdRss(rssXml)
        assertEquals(1, rssEntries.size)
        assertEquals("It\u2019s A &lt;Test&gt;", rssEntries[0].title)
    }
}
