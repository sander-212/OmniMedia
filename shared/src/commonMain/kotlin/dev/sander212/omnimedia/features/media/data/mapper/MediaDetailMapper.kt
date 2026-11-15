package dev.sander212.omnimedia.features.media.data.mapper

import dev.sander212.omnimedia.core.utils.getDeviceLanguage
import dev.sander212.omnimedia.features.media.data.remote.dto.MediaDetailDto
import dev.sander212.omnimedia.features.media.data.remote.dto.VideoDto
import dev.sander212.omnimedia.features.media.domain.model.CastMember
import dev.sander212.omnimedia.features.media.domain.model.MediaDetail
import kotlin.math.round

fun MediaDetailDto.toDomain(): MediaDetail {
    val baseImageUrl = "https://image.tmdb.org/t/p/w185"
    val posterBaseUrl = "https://image.tmdb.org/t/p/w500"
    val deviceLang = getDeviceLanguage().substringBefore("-").lowercase()
    val resolvedTitle = title ?: name ?: ""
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
            when (video.iso6391?.lowercase()) {
                deviceLang -> 0
                "en" -> 1
                "ja" -> 2
                else -> 3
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

    val resolvedOverview = overview?.takeIf { it.isNotBlank() }
        ?: translations?.translations
            ?.firstOrNull { it.iso6391.equals(deviceLang, ignoreCase = true) && !it.data?.overview.isNullOrBlank() }
            ?.data?.overview
        ?: translations?.translations
            ?.firstOrNull { it.iso6391.equals("en", ignoreCase = true) && it.iso31661.equals("US", ignoreCase = true) && !it.data?.overview.isNullOrBlank() }
            ?.data?.overview
        ?: translations?.translations
            ?.firstOrNull { it.iso6391.equals("en", ignoreCase = true) && !it.data?.overview.isNullOrBlank() }
            ?.data?.overview
        ?: "Synopsis is not available."

    val localizedGenres = genres?.map { genre ->
        if (deviceLang == "uk") localizeGenreNameUk(genre.id, genre.name) else genre.name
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
                name = castDto.name,
                role = castDto.character ?: "Unknown Role",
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
