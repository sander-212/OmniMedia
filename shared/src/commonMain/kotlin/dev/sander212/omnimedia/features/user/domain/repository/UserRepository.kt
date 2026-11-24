package dev.sander212.omnimedia.features.user.domain.repository

import dev.sander212.omnimedia.features.user.domain.model.UserProfile

interface UserRepository {
    suspend fun createUserProfile(uid: String, username: String, email: String): Result<Unit>
    suspend fun updateUserProfile(
        uid: String,
        username: String,
        bio: String,
        avatarUrl: String?,
        favoriteGenres: List<Int> = emptyList()
    ): Result<Unit>
    suspend fun uploadAvatar(uid: String, imageBytes: ByteArray): Result<String>
    suspend fun deleteUserAccountData(uid: String): Result<Unit>

    suspend fun getUserProfile(uid: String): Result<UserProfile>
    fun prefetchUserProfile(uid: String)
}
