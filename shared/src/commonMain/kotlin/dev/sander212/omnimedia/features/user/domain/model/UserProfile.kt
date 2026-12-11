package dev.sander212.omnimedia.features.user.domain.model

data class UserProfile(
    val uid: String,
    val username: String,
    val email: String,
    val bio: String?,
    val avatarUrl: String?,
    val favoriteGenres: List<Int> = emptyList(),
    val avatarStoragePath: String? = null,
    val moviesCount: Int? = null,
    val seriesCount: Int? = null,
    val animeCount: Int? = null,
    val updatedAt: Long = 0L
)

data class UploadedAvatar(
    val downloadUrl: String,
    val storagePath: String
)
