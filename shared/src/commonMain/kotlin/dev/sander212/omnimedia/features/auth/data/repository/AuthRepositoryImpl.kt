package dev.sander212.omnimedia.features.auth.data.repository

import com.mmk.kmpauth.google.GoogleAuthProvider as KmpGoogleAuthProvider
import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.EmailAuthProvider
import dev.gitlive.firebase.auth.GoogleAuthProvider
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import kotlinx.coroutines.CancellationException

class AuthRepositoryImpl : AuthRepository {
    override suspend fun signUpWithEmail(email: String, password: String): Result<String> {
        return try {
            val authResult = Firebase.auth.createUserWithEmailAndPassword(email, password)
            val uid = authResult.user?.uid ?: throw Exception("User ID is null")
            Result.success(uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendEmailVerification(): Result<Unit> {
        return try {
            Firebase.auth.currentUser?.sendEmailVerification()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun checkEmailVerified(): Result<Boolean> {
        return try {
            val user = Firebase.auth.currentUser
            user?.reload()
            Result.success(user?.isEmailVerified == true)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signInWithEmail(email: String, password: String): Result<Unit> {
        return try {
            val authResult = Firebase.auth.signInWithEmailAndPassword(email.trim(), password)
            if (authResult.user?.isEmailVerified == true) {
                Result.success(Unit)
            } else {
                // Do not leave an unverified user silently signed in on login failure.
                runCatching { Firebase.auth.signOut() }
                Result.failure(Exception("Please verify your email address first."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun sendPasswordResetEmail(email: String): Result<Unit> {
        return try {
            Firebase.auth.sendPasswordResetEmail(email)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signInWithGoogle(idToken: String, accessToken: String?): Result<String> {
        return try {
            val credential = GoogleAuthProvider.credential(idToken, accessToken = accessToken)
            val authResult = Firebase.auth.signInWithCredential(credential)
            val uid = authResult.user?.uid ?: throw Exception("User ID is null")
            Result.success(uid)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun signOut() {
        runCatching { KmpGoogleAuthProvider.get().signOut() }
        Firebase.auth.signOut()
    }

    override suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser ?: throw Exception("User not logged in")
            val email = user.email ?: throw Exception("Email not found")
            val credential = EmailAuthProvider.credential(email, currentPassword)
            try {
                user.reauthenticate(credential)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.message?.lowercase() ?: ""
                if (msg.contains("invalid") || msg.contains("wrong") || msg.contains("credential")) {
                    return Result.failure(IllegalArgumentException("Current password is incorrect"))
                }
                return Result.failure(e)
            }
            user.updatePassword(newPassword)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun reauthenticateWithPassword(password: String): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser ?: throw Exception("User not logged in")
            val email = user.email ?: throw Exception("Email not found")
            val credential = EmailAuthProvider.credential(email, password)
            user.reauthenticate(credential)
            Result.success(Unit)
        } catch (e: Exception) {
            val msg = e.message?.lowercase() ?: ""
            if (msg.contains("invalid") || msg.contains("wrong") || msg.contains("credential")) {
                Result.failure(IllegalArgumentException("Current password is incorrect"))
            } else {
                Result.failure(e)
            }
        }
    }

    override suspend fun reauthenticateWithGoogle(idToken: String, accessToken: String?): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser ?: throw Exception("User not logged in")
            val credential = GoogleAuthProvider.credential(idToken, accessToken = accessToken)
            user.reauthenticate(credential)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteCurrentUser(): Result<Unit> {
        return try {
            val user = Firebase.auth.currentUser ?: throw Exception("User not logged in")
            user.delete()
            runCatching { Firebase.auth.signOut() }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override fun isEmailPasswordUser(): Boolean {
        val user = Firebase.auth.currentUser ?: return false
        val providerIds = user.providerData.map { it.providerId.lowercase() }
        if (providerIds.any { it.contains("google") }) return false
        return providerIds.contains("password") || !user.email.isNullOrBlank()
    }
}
