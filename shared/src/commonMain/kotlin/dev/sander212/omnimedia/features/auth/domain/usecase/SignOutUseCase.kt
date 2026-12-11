package dev.sander212.omnimedia.features.auth.domain.usecase

import dev.gitlive.firebase.Firebase
import dev.gitlive.firebase.auth.auth
import dev.sander212.omnimedia.features.auth.domain.repository.AuthRepository
import dev.sander212.omnimedia.features.friends.domain.repository.FriendsRepository
import dev.sander212.omnimedia.features.library.domain.repository.LibraryRepository
import dev.sander212.omnimedia.features.review.domain.repository.ReviewRepository
import dev.sander212.omnimedia.features.user.domain.repository.UserRepository

class SignOutUseCase(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val friendsRepository: FriendsRepository,
    private val reviewRepository: ReviewRepository,
    private val libraryRepository: LibraryRepository
) {
    suspend operator fun invoke() {
        val currentUid = Firebase.auth.currentUser?.uid
        authRepository.signOut()
        userRepository.clearLocalCache()
        friendsRepository.clearLocalCache()
        reviewRepository.clearLocalCache()
        if (!currentUid.isNullOrBlank()) {
            libraryRepository.clearLocalCacheForUser(currentUid)
        }
    }
}