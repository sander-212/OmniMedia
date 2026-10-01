package dev.sander212.omnimedia.features.user.data.repository

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.firestore.FieldValue
import dev.gitlive.firebase.firestore.firestore
import dev.gitlive.firebase.storage.storage
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository
import dev.sander212.omnimedia.features.user.domain.model.UserProfile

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

    override suspend fun updateUserProfile(uid: String, username: String, bio: String, avatarUrl: String?): Result<Unit> {
        return try {
            val updates = mutableMapOf<String, Any>(
                "username" to username,
                "bio" to bio
            )
            if (avatarUrl != null) {
                updates["avatarUrl"] = avatarUrl
            }

            Firebase.firestore
                .collection("users")
                .document(uid)
                .update(updates)

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun uploadAvatar(uid: String, imageBytes: ByteArray): Result<String> {
        return try {
            val storageRef = Firebase.storage.reference.child("avatars/$uid.jpg")

            storageRef.putData(imageBytes.toFirebaseData())

            val downloadUrl = storageRef.getDownloadUrl()

            Result.success(downloadUrl)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun getUserProfile(uid: String): Result<UserProfile> {
        return try {
            val snapshot = Firebase.firestore.collection("users").document(uid).get()

            if (snapshot.exists) {
                val username = snapshot.get<String>("username")
                val email = snapshot.get<String>("email")

                val bio = try { snapshot.get<String>("bio") } catch (e: Exception) { null }
                val avatarUrl = try { snapshot.get<String>("avatarUrl") } catch (e: Exception) { null }

                val userProfile = UserProfile(
                    uid = uid,
                    username = username,
                    email = email,
                    bio = if (bio.isNullOrBlank()) null else bio,
                    avatarUrl = if (avatarUrl.isNullOrBlank()) null else avatarUrl
                )
                Result.success(userProfile)
            } else {
                Result.failure(Exception("Користувача не знайдено в базі даних"))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}