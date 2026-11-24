package dev.sander212.omnimedia.features.auth.domain.repository

interface AuthRepository {
    suspend fun signUpWithEmail(email: String, password: String): Result<String>
    suspend fun sendEmailVerification(): Result<Unit>
    suspend fun checkEmailVerified(): Result<Boolean>
    suspend fun signInWithEmail(email: String, password: String): Result<Unit>
    suspend fun signInWithGoogle(idToken: String, accessToken: String? = null): Result<String>
    suspend fun signOut()
    suspend fun sendPasswordResetEmail(email: String): Result<Unit>
    suspend fun changePassword(currentPassword: String, newPassword: String): Result<Unit>
    suspend fun reauthenticateWithPassword(password: String): Result<Unit>
    suspend fun reauthenticateWithGoogle(idToken: String, accessToken: String? = null): Result<Unit>
    suspend fun deleteCurrentUser(): Result<Unit>
    fun isEmailPasswordUser(): Boolean
}
