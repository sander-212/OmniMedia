package dev.sander212.omnimedia.features.user.domain.repository

interface UserRepository {
    suspend fun createUserProfile(uid: String, username: String, email: String): Result<Unit>
}