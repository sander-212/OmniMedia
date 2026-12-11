package dev.sander212.omnimedia.core.deeplink

import dev.sander212.omnimedia.features.media.domain.model.MediaType
import io.ktor.http.Url
import io.ktor.http.encodeURLQueryComponent
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface DeepLinkDestination {
    data class Media(
        val mediaId: Int,
        val mediaType: MediaType,
        val isMovie: Boolean = mediaType == MediaType.MOVIE,
        val title: String = "",
        val posterUrl: String = "",
        val rating: String = "0.0"
    ) : DeepLinkDestination

    data class UserProfile(
        val userId: String,
        val username: String = ""
    ) : DeepLinkDestination

    data class PartyRoom(
        val roomCode: String
    ) : DeepLinkDestination
}

object DeepLinkHandler {
    const val WEB_BASE_URL = "https://omnimedia-8d0bf.web.app"
    private const val TMDB_POSTER_BASE = "https://image.tmdb.org/t/p/w500/"

    private val _pendingDestination = MutableStateFlow<DeepLinkDestination?>(null)
    val pendingDestination: StateFlow<DeepLinkDestination?> = _pendingDestination.asStateFlow()

    private val _pendingHomeTab = MutableStateFlow<Int?>(null)
    val pendingHomeTab: StateFlow<Int?> = _pendingHomeTab.asStateFlow()

    fun requestHomeTab(tabIndex: Int) {
        _pendingHomeTab.value = tabIndex
    }

    fun consumeHomeTab() {
        _pendingHomeTab.value = null
    }

    fun buildMediaShareUrl(
        mediaId: Int,
        mediaType: MediaType,
        isMovie: Boolean = mediaType == MediaType.MOVIE,
        title: String = "",
        posterUrl: String = "",
        rating: String = "",
        year: String = ""
    ): String {
        val base = "$WEB_BASE_URL/media/${mediaType.name}/$mediaId"
        val params = buildList {
            if (mediaType == MediaType.ANIME && isMovie) {
                add("isMovie=1")
            }
            if (title.isNotBlank()) {
                add("title=${title.trim().encodeURLQueryComponent()}")
            }
            val posterFile = posterUrl.substringAfterLast("/", "").trim()
            if (posterFile.isNotBlank()) {
                add("poster=${posterFile.encodeURLQueryComponent()}")
            }
            if (rating.isNotBlank() && rating != "0.0") {
                add("rating=${rating.trim().encodeURLQueryComponent()}")
            }
            if (year.isNotBlank()) {
                add("year=${year.trim().encodeURLQueryComponent()}")
            }
        }
        return if (params.isEmpty()) base else "$base?${params.joinToString("&")}"
    }

    fun buildMediaAppUrl(mediaId: Int, mediaType: MediaType): String {
        return "$WEB_BASE_URL/media/${mediaType.name}/$mediaId"
    }

    fun buildProfileShareUrl(userId: String, username: String): String {
        val cleanName = username.trim().replace(" ", "_")
        return "$WEB_BASE_URL/user/$userId?username=${cleanName.encodeURLQueryComponent()}"
    }

    fun buildPartyShareUrl(roomCode: String): String {
        val cleanCode = roomCode.uppercase().filter { it.isLetterOrDigit() }.take(6)
        return "$WEB_BASE_URL/party/$cleanCode"
    }

    private fun resolvePosterUrl(rawPoster: String?): String {
        val clean = rawPoster?.trim().orEmpty()
        if (clean.isBlank() || clean.contains("..")) return ""
        return when {
            clean.startsWith("https://image.tmdb.org/") -> clean
            !clean.contains("://") && clean.all { ch ->
                ch.isLetterOrDigit() || ch == '_' || ch == '.' || ch == '/' || ch == '-'
            } -> TMDB_POSTER_BASE + clean.removePrefix("/")
            else -> ""
        }
    }

    private fun parseIsMovieParam(raw: String?, mediaType: MediaType): Boolean {
        return when (raw?.trim()?.lowercase()) {
            "1", "true" -> true
            "0", "false" -> false
            else -> mediaType == MediaType.MOVIE
        }
    }

    fun handleUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val parsed = runCatching { Url(rawUrl.trim()) }.getOrNull() ?: return false

        val segments = parsed.pathSegments.filter { it.isNotBlank() }
        val host = parsed.host.lowercase()
        val scheme = parsed.protocol.name.lowercase()

        // 1. Custom scheme: omnimedia://media/MOVIE/550 or omnimedia://user/uid123
        if (scheme == "omnimedia") {
            when (host) {
                "media" -> {
                    val typeStr = segments.getOrNull(0)?.uppercase() ?: "MOVIE"
                    val idStr = segments.getOrNull(1)?.substringBefore("-") ?: return false
                    val mediaId = idStr.toIntOrNull() ?: return false
                    val mediaType = runCatching { MediaType.valueOf(typeStr) }.getOrDefault(MediaType.MOVIE)
                    val isMovie = parseIsMovieParam(parsed.parameters["isMovie"], mediaType)
                    val title = parsed.parameters["title"].orEmpty()
                    val posterUrl = resolvePosterUrl(parsed.parameters["poster"])
                    val rating = parsed.parameters["rating"]?.ifBlank { "0.0" } ?: "0.0"
                    _pendingDestination.value = DeepLinkDestination.Media(
                        mediaId = mediaId,
                        mediaType = mediaType,
                        isMovie = isMovie,
                        title = title,
                        posterUrl = posterUrl,
                        rating = rating
                    )
                    return true
                }
                "user" -> {
                    val uid = segments.getOrNull(0) ?: return false
                    if (uid.isBlank()) return false
                    val username = parsed.parameters["username"].orEmpty().replace("_", " ")
                    _pendingDestination.value = DeepLinkDestination.UserProfile(
                        userId = uid,
                        username = username
                    )
                    return true
                }
                "party" -> {
                    val code = segments.getOrNull(0)?.uppercase()?.filter { it.isLetterOrDigit() }?.take(6)
                        ?: return false
                    if (code.length != 6) return false
                    _pendingDestination.value = DeepLinkDestination.PartyRoom(roomCode = code)
                    return true
                }
            }
        }

        // 2. TMDb web links: https://www.themoviedb.org/movie/550 or https://www.themoviedb.org/tv/1399
        if (host == "www.themoviedb.org" || host == "themoviedb.org" || host == "m.themoviedb.org") {
            val category = segments.getOrNull(0)?.lowercase()
            val idSegment = segments.getOrNull(1)?.substringBefore("-")
            val mediaId = idSegment?.toIntOrNull()
            if (mediaId != null && (category == "movie" || category == "tv")) {
                val explicitType = parsed.parameters["omnimedia_type"]?.uppercase()?.let {
                    runCatching { MediaType.valueOf(it) }.getOrNull()
                }
                val resolvedType = explicitType ?: if (category == "movie") MediaType.MOVIE else MediaType.SERIAL
                _pendingDestination.value = DeepLinkDestination.Media(
                    mediaId = mediaId,
                    mediaType = resolvedType,
                    isMovie = category == "movie"
                )
                return true
            }
        }

        // 3. Query-parameter based deep links (?type=media&mediaType=MOVIE&id=550 or ?type=user&uid=...)
        val queryType = parsed.parameters["type"]?.lowercase()
        if (queryType == "media") {
            val mediaId = parsed.parameters["id"]?.toIntOrNull()
            if (mediaId != null) {
                val typeStr = parsed.parameters["mediaType"]?.uppercase() ?: "MOVIE"
                val mediaType = runCatching { MediaType.valueOf(typeStr) }.getOrDefault(MediaType.MOVIE)
                val isMovie = parseIsMovieParam(parsed.parameters["isMovie"], mediaType)
                val title = parsed.parameters["title"].orEmpty()
                val posterUrl = resolvePosterUrl(parsed.parameters["poster"])
                val rating = parsed.parameters["rating"]?.ifBlank { "0.0" } ?: "0.0"
                _pendingDestination.value = DeepLinkDestination.Media(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    isMovie = isMovie,
                    title = title,
                    posterUrl = posterUrl,
                    rating = rating
                )
                return true
            }
        } else if (queryType == "user") {
            val uid = parsed.parameters["uid"]
            if (!uid.isNullOrBlank()) {
                val username = parsed.parameters["username"].orEmpty().replace("_", " ")
                _pendingDestination.value = DeepLinkDestination.UserProfile(
                    userId = uid,
                    username = username
                )
                return true
            }
        } else if (queryType == "party") {
            val code = parsed.parameters["code"]?.uppercase()?.filter { it.isLetterOrDigit() }?.take(6)
            if (code != null && code.length == 6) {
                _pendingDestination.value = DeepLinkDestination.PartyRoom(roomCode = code)
                return true
            }
        }

        // 4. OmniMedia web path links: /media/MOVIE/550, /user/uid123, or GitHub Pages /OmniMedia/media/...
        val normalizedSegments = if (segments.firstOrNull()?.equals("omnimedia", ignoreCase = true) == true) {
            segments.drop(1)
        } else {
            segments
        }
        val firstSegment = normalizedSegments.getOrNull(0)?.lowercase()
        when (firstSegment) {
            "media" -> {
                val typeStr = normalizedSegments.getOrNull(1)?.uppercase() ?: "MOVIE"
                val idStr = normalizedSegments.getOrNull(2)?.substringBefore("-") ?: return false
                val mediaId = idStr.toIntOrNull() ?: return false
                val mediaType = runCatching { MediaType.valueOf(typeStr) }.getOrDefault(MediaType.MOVIE)
                val isMovie = parseIsMovieParam(parsed.parameters["isMovie"], mediaType)
                val title = parsed.parameters["title"].orEmpty()
                val posterUrl = resolvePosterUrl(parsed.parameters["poster"])
                val rating = parsed.parameters["rating"]?.ifBlank { "0.0" } ?: "0.0"
                _pendingDestination.value = DeepLinkDestination.Media(
                    mediaId = mediaId,
                    mediaType = mediaType,
                    isMovie = isMovie,
                    title = title,
                    posterUrl = posterUrl,
                    rating = rating
                )
                return true
            }
            "user", "profile" -> {
                val uid = normalizedSegments.getOrNull(1) ?: return false
                if (uid.isBlank()) return false
                val username = parsed.parameters["username"].orEmpty().replace("_", " ")
                _pendingDestination.value = DeepLinkDestination.UserProfile(
                    userId = uid,
                    username = username
                )
                return true
            }
            "party" -> {
                val code = normalizedSegments.getOrNull(1)?.uppercase()?.filter { it.isLetterOrDigit() }?.take(6)
                    ?: return false
                if (code.length != 6) return false
                _pendingDestination.value = DeepLinkDestination.PartyRoom(roomCode = code)
                return true
            }
        }

        return false
    }

    fun consumeDestination() {
        _pendingDestination.value = null
    }
}
