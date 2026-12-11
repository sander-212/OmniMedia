package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.friends.domain.repository.FriendsRepository
import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class DeleteAccountUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val reviewRepository: ReviewRepository,
    private val libraryRepository: LibraryRepository,
    private val friendsRepository: FriendsRepository
) {
    suspend fun deleteWithPassword(password: String): Result<Unit> {
        if (password.isBlank()) {
            return Result.failure(IllegalArgumentException("Please enter your current password"))
        }
        val reauth = authRepository.reauthenticateWithPassword(password)
        if (reauth.isFailure) {
            return reauth
        }
        return wipeAllDataAndDeleteAuth()
    }

    suspend fun deleteWithGoogle(idToken: String, accessToken: String?): Result<Unit> {
        if (idToken.isBlank()) {
            return Result.failure(IllegalArgumentException("Google verification failed"))
        }
        val reauth = authRepository.reauthenticateWithGoogle(idToken, accessToken)
        if (reauth.isFailure) {
            return reauth
        }
        return wipeAllDataAndDeleteAuth()
    }

    private suspend fun wipeAllDataAndDeleteAuth(): Result<Unit> {
        val uid = Firebase.auth.currentUser?.uid
            ?: return Result.failure(Exception("User not logged in"))

        // 1. Delete all reviews & ratings and recalculate OmniRatings in media_stats.
        val reviewsResult = reviewRepository.deleteAllUserReviewsAndRatings(uid)
        if (reviewsResult.isFailure) {
            return reviewsResult
        }

        // 2. Delete avatar in Storage, library, friends (+ reverse links), requests, notifications, and profile doc.
        val dataResult = userRepository.deleteUserAccountData(uid)
        if (dataResult.isFailure) {
            return dataResult
        }

        // 3. Delete Firebase Auth account permanently (retry once on transient error).
        var authDeleteResult = authRepository.deleteCurrentUser()
        if (authDeleteResult.isFailure) {
            authDeleteResult = authRepository.deleteCurrentUser()
        }

        // 4. Clear local repository caches regardless so wiped data is never served from memory.
        libraryRepository.clearLocalCacheForUser(uid)
        friendsRepository.clearLocalCache()
        reviewRepository.clearLocalCache()
        userRepository.clearLocalCache()

        return authDeleteResult
    }
}
