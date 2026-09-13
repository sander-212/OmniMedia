package dev.sander212.omnimedia.features.user.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.firestore
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class UserRepositoryImpl : UserRepository {
    override suspend fun createUserProfile(uid: String, username: String, email: String): Result<Unit> {
        return try {
            val userData = mapOf(
                "uid" to uid,
                "username" to username,
                "email" to email,
                "createdAt" to FieldValue.serverTimestamp
            )

            Firebase.firestore
                .collection("users")
                .document(uid)
                .set(userData, merge = true)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}