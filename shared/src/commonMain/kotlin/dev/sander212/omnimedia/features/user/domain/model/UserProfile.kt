package dev.sander212.omnimedia.features.user.domain.model

data class UserProfile(
    val uid: String,
    val username: String,
    val email: String,
    val bio: String?,
    val avatarUrl: String?,
    val favoriteGenres: List<Int> = emptyList()
)
