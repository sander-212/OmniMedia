package dev.sander212.omnimedia.features.profile.presentation

import omnimedia.shared.generated.resources.*

object ProfileGenreOptions {
    val ALL: List<ProfileGenreOption> = listOf(
        ProfileGenreOption(28, Res.string.genre_action),
        ProfileGenreOption(12, Res.string.genre_adventure),
        ProfileGenreOption(16, Res.string.genre_animation),
        ProfileGenreOption(35, Res.string.genre_comedy),
        ProfileGenreOption(80, Res.string.genre_crime),
        ProfileGenreOption(99, Res.string.genre_documentary),
        ProfileGenreOption(18, Res.string.genre_drama),
        ProfileGenreOption(10751, Res.string.genre_family),
        ProfileGenreOption(14, Res.string.genre_fantasy),
        ProfileGenreOption(36, Res.string.genre_history),
        ProfileGenreOption(27, Res.string.genre_horror),
        ProfileGenreOption(10402, Res.string.genre_music),
        ProfileGenreOption(9648, Res.string.genre_mystery),
        ProfileGenreOption(10749, Res.string.genre_romance),
        ProfileGenreOption(878, Res.string.genre_scifi),
        ProfileGenreOption(53, Res.string.genre_thriller),
        ProfileGenreOption(10752, Res.string.genre_war),
        ProfileGenreOption(37, Res.string.genre_western),
        ProfileGenreOption(10762, Res.string.genre_kids)
    )

    val VALID_IDS: Set<Int> = ALL.map { it.id }.toSet()
}
