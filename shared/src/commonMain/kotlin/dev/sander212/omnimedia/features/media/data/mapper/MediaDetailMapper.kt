package dev.sander212.omnimedia.features.media.data.mapper

import dev.sander212.omnimedia.core.utils.isUkrainianOrRussianLocale
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.data.remote.dto.TranslationDto
import dev.sander212.omnimedia.features.media.data.remote.dto.VideoDto
import dev.sander212.omnimedia.features.media.domain.model.CastMember
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import kotlin.math.round

fun MediaDetailDto.toDomain(): MediaDetail {
    val baseImageUrl = "https://image.tmdb.org/t/p/w185"
    val posterBaseUrl = "https://image.tmdb.org/t/p/w500"
    val isUkOrRu = isUkrainianOrRussianLocale()
    val translationsList = translations?.translations.orEmpty()
    val primaryTitle = title ?: name ?: ""

    val resolvedTitle = if (isUkOrRu) {
        translationsList.findTitle("uk", "UA")
            ?: primaryTitle.takeIf { it.containsCyrillic() }
            ?: translationsList.findTitle("ru", "RU")
            ?: translationsList.findTitle("en", "US")
            ?: translationsList.findTitle("en")
            ?: primaryTitle
    } else {
        translationsList.findTitle("en", "US")
            ?: translationsList.findTitle("en")
            ?: primaryTitle
    }

    val resolvedPoster = posterPath?.let { "$posterBaseUrl$it" } ?: ""
    val resolvedRating = voteAverage?.let { (round(it * 10) / 10).toString() } ?: "0.0"

    val youtubeVideos = videos?.results?.filter {
        it.site.equals("YouTube", ignoreCase = true)
    }.orEmpty()

    val trailer = youtubeVideos.sortedWith(
        compareBy<VideoDto> { video ->
            when {
                video.type.equals("Trailer", ignoreCase = true) -> 0
                video.type.equals("Teaser", ignoreCase = true) -> 1
                video.type.equals("Opening", ignoreCase = true) -> 2
                else -> 3
            }
        }.thenBy { video ->
            val videoLang = video.iso6391?.lowercase()
            if (isUkOrRu) {
                when (videoLang) {
                    "uk" -> 0
                    "ru" -> 1
                    "en" -> 2
                    "ja" -> 3
                    else -> 4
                }
            } else {
                when (videoLang) {
                    "en" -> 0
                    "ja" -> 1
                    else -> 2
                }
            }
        }.thenByDescending { it.official == true }
    ).firstOrNull()

    val rawDate = releaseDate ?: firstAirDate ?: ""
    val year = if (rawDate.length >= 4) rawDate.take(4) else "N/A"

    val directorObj = credits?.crew?.firstOrNull {
        it.job.equals("Director", ignoreCase = true) ||
                it.job.equals("Series Director", ignoreCase = true) ||
                it.job.equals("Executive Producer", ignoreCase = true)
    }

    val resolvedOverview = if (isUkOrRu) {
        overview?.takeIf { it.isNotBlank() }
            ?: translationsList.findOverview("uk", "UA")
            ?: translationsList.findOverview("ru", "RU")
            ?: translationsList.findOverview("en", "US")
            ?: translationsList.findOverview("en")
            ?: "Опис відсутній."
    } else {
        overview?.takeIf { it.isNotBlank() }
            ?: translationsList.findOverview("en", "US")
            ?: translationsList.findOverview("en")
            ?: "Synopsis is not available."
    }

    val localizedGenres = genres?.map { genre ->
        if (isUkOrRu) localizeGenreNameUk(genre.id, genre.name) else genre.name
    } ?: emptyList()

    return MediaDetail(
        id = id,
        title = resolvedTitle,
        posterUrl = resolvedPoster,
        rating = resolvedRating,
        overview = resolvedOverview,
        genres = localizedGenres,
        cast = credits?.cast?.take(15)?.map { castDto ->
            CastMember(
                id = castDto.id,
                name = castDto.name,
                role = castDto.character?.trim().orEmpty(),
                imageUrl = castDto.profilePath?.let { "$baseImageUrl$it" }
            )
        } ?: emptyList(),
        trailerKey = trailer?.key,
        releaseYear = year,
        director = directorObj?.name,
        voteCount = voteCount ?: 0,
        runtimeMinutes = runtime?.takeIf { it > 0 } ?: episodeRunTime?.firstOrNull { it > 0 }
    )
}

private fun String.containsCyrillic(): Boolean {
    return any { it in '\u0400'..'\u04FF' }
}

private fun List<TranslationDto>.findTitle(iso6391: String, preferredRegion: String? = null): String? {
    val matches = filter {
        it.iso6391.equals(iso6391, ignoreCase = true) &&
            (!it.data?.title.isNullOrBlank() || !it.data?.name.isNullOrBlank())
    }
    val chosen = preferredRegion?.let { region ->
        matches.firstOrNull { it.iso31661.equals(region, ignoreCase = true) }
    } ?: matches.firstOrNull()
    return chosen?.data?.title?.takeIf { it.isNotBlank() }
        ?: chosen?.data?.name?.takeIf { it.isNotBlank() }
}

private fun List<TranslationDto>.findOverview(iso6391: String, preferredRegion: String? = null): String? {
    val matches = filter {
        it.iso6391.equals(iso6391, ignoreCase = true) && !it.data?.overview.isNullOrBlank()
    }
    val chosen = preferredRegion?.let { region ->
        matches.firstOrNull { it.iso31661.equals(region, ignoreCase = true) }
    } ?: matches.firstOrNull()
    return chosen?.data?.overview?.takeIf { it.isNotBlank() }
}

private fun localizeGenreNameUk(id: Int?, rawName: String): String {
    return when (id) {
        10759 -> "Бойовик та пригоди"
        10765 -> "Фантастика та фентезі"
        10768 -> "Військовий та політика"
        10762 -> "Дитячий"
        10763 -> "Новини"
        10764 -> "Реаліті-шоу"
        10766 -> "Мильна опера"
        10767 -> "Ток-шоу"
        else -> when (rawName) {
            "Action & Adventure" -> "Бойовик та пригоди"
            "Sci-Fi & Fantasy" -> "Фантастика та фентезі"
            "War & Politics" -> "Військовий та політика"
            "Kids" -> "Дитячий"
            "Reality" -> "Реаліті-шоу"
            "Talk" -> "Ток-шоу"
            "Soap" -> "Мильна опера"
            else -> rawName
        }
    }
}
