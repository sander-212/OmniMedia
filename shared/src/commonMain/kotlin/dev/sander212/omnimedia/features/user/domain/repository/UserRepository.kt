package dev.sander212.omnimedia.features.user.domain.repository

import dev.sander212.omnimedia.features.user.domain.model.UploadedAvatar
import dev.sander212.omnimedia.features.user.domain.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface UserRepository {
    suspend fun createUserProfile(uid: String, username: String, email: String): Result<Unit>

    suspend fun updateUserProfile(
        uid: String,
        username: String,
        bio: String,
        avatarUrl: String? = null,
        avatarStoragePath: String? = null,
        favoriteGenres: List<Int> = emptyList()
    ): Result<UserProfile>

    suspend fun uploadAvatar(uid: String, imageBytes: ByteArray): Result<UploadedAvatar>

    suspend fun fetchAvatarBytes(url: String): Result<ByteArray>

    suspend fun deleteUserAccountData(uid: String): Result<Unit>

    suspend fun getUserProfile(uid: String, forceRefresh: Boolean = false): Result<UserProfile>

    fun getCachedUserProfile(uid: String): UserProfile?

    fun observeUserProfile(uid: String): Flow<UserProfile?>

    fun prefetchUserProfile(uid: String)

    fun seedCachedProfile(profile: UserProfile)

    fun clearLocalCache()
}
