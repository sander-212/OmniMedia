package dev.sander212.omnimedia.features.media.presentation.detail

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.library.domain.usecase.AddMediaToListUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.CheckMediaListStatusUseCase
import dev.sander212.omnimedia.features.library.domain.usecase.RemoveMediaFromListUseCase
import dev.sander212.omnimedia.features.library.presentation.LibraryListType
import dev.sander212.omnimedia.features.media.domain.model.MediaPreview
import dev.sander212.omnimedia.features.media.domain.usecase.GetMediaDetailUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.GetMediaReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.RemoveUserReviewUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.SubmitReviewUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.ToggleReviewLikeUseCase
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MediaDetailScreenModel(
    private val getMediaDetailUseCase: GetMediaDetailUseCase,
    private val addMediaToListUseCase: AddMediaToListUseCase,
    private val checkMediaListStatusUseCase: CheckMediaListStatusUseCase,
    private val removeMediaFromListUseCase: RemoveMediaFromListUseCase,
    private val getMediaReviewsUseCase: GetMediaReviewsUseCase,
    private val submitReviewUseCase: SubmitReviewUseCase,
    private val removeUserReviewUseCase: RemoveUserReviewUseCase,
    private val toggleReviewLikeUseCase: ToggleReviewLikeUseCase
) : StateScreenModel<MediaDetailState>(MediaDetailState()) {

    fun onEvent(event: MediaDetailEvent) {
        when (event) {
            is MediaDetailEvent.OnInit -> {
                val isSameItem = state.value.mediaPreview?.canonicalKey == event.item.canonicalKey &&
                        state.value.detail != null &&
                        !state.value.isLoading
                if (isSameItem) {
                    loadReviewsAndRating(event.item)
                    return
                }

                loadMediaDetail(event.item)
            }

            is MediaDetailEvent.OnRetryClicked -> {
                val item = state.value.mediaPreview ?: return
                if (state.value.isLoading) return
                loadMediaDetail(item)
            }

            is MediaDetailEvent.OnRefreshReviews -> {
                val item = state.value.mediaPreview ?: return
                loadReviewsAndRating(item)
            }

            is MediaDetailEvent.SetAddSheetVisibility -> {
                mutableState.update { it.copy(isAddSheetVisible = event.isVisible) }
            }

            is MediaDetailEvent.OnConfirmAddToList -> {
                val item = state.value.mediaPreview ?: return
                mutableState.update { it.copy(isAddingToList = true) }
                screenModelScope.launch {
                    addMediaToListUseCase(item, event.listType).fold(
                        onSuccess = {
                            if (event.listType == LibraryListType.PLAN_TO_WATCH &&
                                (state.value.omniRating.currentUserRating != null || state.value.omniRating.currentUserReview != null)
                            ) {
                                removeUserReviewUseCase(item.id, item.mediaType, item.isMovie)
                                loadReviewsAndRating(item)
                            }
                            mutableState.update {
                                it.copy(
                                    isAddingToList = false,
                                    addedToListType = event.listType,
                                    omniRating = if (event.listType == LibraryListType.PLAN_TO_WATCH) {
                                        it.omniRating.copy(currentUserRating = null, currentUserReview = null)
                                    } else {
                                        it.omniRating
                                    }
                                )
                            }
                        },
                        onFailure = { err ->
                            mutableState.update { it.copy(isAddingToList = false, error = err.message) }
                        }
                    )
                }
            }

            is MediaDetailEvent.OnQuickRateSelected -> {
                val current = state.value
                if (current.isQuickRatingSaving) return
                val currentList = current.addedToListType
                val canRate = currentList == LibraryListType.WATCHED ||
                        currentList == LibraryListType.FAVORITES ||
                        currentList == LibraryListType.DROPPED
                if (!canRate) return

                val item = current.mediaPreview ?: return
                val previousRating = current.omniRating.currentUserRating
                val releaseYear = current.detail?.releaseYear ?: ""
                mutableState.update {
                    it.copy(
                        isQuickRatingSaving = true,
                        omniRating = it.omniRating.copy(currentUserRating = event.rating)
                    )
                }
                screenModelScope.launch {
                    submitReviewUseCase(
                        mediaPreview = item,
                        releaseYear = releaseYear,
                        rating = event.rating,
                        text = null,
                        containsSpoilers = null
                    ).onSuccess {
                        loadReviewsAndRating(item)
                        mutableState.update { it.copy(isQuickRatingSaving = false) }
                    }.onFailure { err ->
                        mutableState.update {
                            it.copy(
                                isQuickRatingSaving = false,
                                omniRating = it.omniRating.copy(currentUserRating = previousRating),
                                error = err.message
                            )
                        }
                    }
                }
            }

            is MediaDetailEvent.OnToggleReviewLike -> {
                val review = event.review
                if (review.isOwnReview) return

                val optimisticLiked = !review.isLikedByCurrentUser
                val optimisticCount = if (optimisticLiked) {
                    review.likesCount + 1
                } else {
                    (review.likesCount - 1).coerceAtLeast(0)
                }

                mutableState.update { current ->
                    current.copy(
                        reviews = current.reviews.map { item ->
                            if (item.userId == review.userId) {
                                item.copy(
                                    isLikedByCurrentUser = optimisticLiked,
                                    likesCount = optimisticCount
                                )
                            } else item
                        }
                    )
                }

                screenModelScope.launch {
                    toggleReviewLikeUseCase(
                        mediaId = review.mediaId,
                        mediaType = review.mediaType,
                        reviewAuthorId = review.userId,
                        isMovie = review.isMovie
                    ).onSuccess { updatedReview ->
                        mutableState.update { current ->
                            current.copy(
                                reviews = current.reviews.map { item ->
                                    if (item.userId == updatedReview.userId) updatedReview else item
                                }
                            )
                        }
                    }.onFailure {
                        mutableState.update { current ->
                            current.copy(
                                reviews = current.reviews.map { item ->
                                    if (item.userId == review.userId) review else item
                                }
                            )
                        }
                    }
                }
            }

            is MediaDetailEvent.OnDeleteOwnReview -> {
                val current = state.value
                val item = current.mediaPreview ?: return
                val previousReviews = current.reviews
                val previousOmniRating = current.omniRating
                mutableState.update { state ->
                    state.copy(
                        reviews = state.reviews.filterNot { it.isOwnReview },
                        omniRating = state.omniRating.copy(
                            currentUserReview = state.omniRating.currentUserReview?.copy(text = "", containsSpoilers = false)
                        )
                    )
                }
                screenModelScope.launch {
                    removeUserReviewUseCase.deleteReviewTextOnly(item.id, item.mediaType, item.isMovie)
                        .onSuccess {
                            loadReviewsAndRating(item)
                        }
                        .onFailure { err ->
                            mutableState.update {
                                it.copy(
                                    reviews = previousReviews,
                                    omniRating = previousOmniRating,
                                    error = err.message
                                )
                            }
                        }
                }
            }

            is MediaDetailEvent.OnRemoveFromList -> {
                val item = state.value.mediaPreview ?: return
                mutableState.update { it.copy(isAddSheetVisible = false, isAddingToList = true) }
                screenModelScope.launch {
                    removeMediaFromListUseCase(item.id, item.isMovie).fold(
                        onSuccess = {
                            removeUserReviewUseCase(item.id, item.mediaType, item.isMovie)
                            loadReviewsAndRating(item)
                            mutableState.update {
                                it.copy(
                                    isAddingToList = false,
                                    addedToListType = null,
                                    reviews = it.reviews.filterNot { review -> review.isOwnReview },
                                    omniRating = it.omniRating.copy(
                                        currentUserRating = null,
                                        currentUserReview = null
                                    ),
                                    addSuccessMessage = "REMOVED_FROM_LIST"
                                )
                            }
                        },
                        onFailure = { err ->
                            mutableState.update { it.copy(isAddingToList = false, error = err.message) }
                        }
                    )
                }
            }

            is MediaDetailEvent.ClearMessages -> {
                mutableState.update { it.copy(addSuccessMessage = null, error = null) }
            }

            MediaDetailEvent.OnBackClicked -> { }
            MediaDetailEvent.OnTrailerClicked -> { }
        }
    }

    private fun loadMediaDetail(item: MediaPreview) {
        screenModelScope.launch {
            mutableState.update {
                MediaDetailState(
                    isLoading = true,
                    mediaPreview = item
                )
            }

            val detailDeferred = async {
                getMediaDetailUseCase(item.id, item.isMovie)
            }
            val statusDeferred = async {
                checkMediaListStatusUseCase(item.id, item.isMovie)
            }
            val reviewsDeferred = async {
                getMediaReviewsUseCase(item.id, item.mediaType, item.isMovie)
            }

            val detailResult = detailDeferred.await()
            val statusResult = statusDeferred.await()
            val reviewsResult = reviewsDeferred.await()

            mutableState.update { current ->
                val basePreview = current.mediaPreview ?: item
                val resultDetail = detailResult.getOrNull()
                val updatedPreview = if (resultDetail != null) {
                    basePreview.copy(
                        title = resultDetail.title.ifBlank { basePreview.title },
                        posterUrl = basePreview.posterUrl.ifBlank { resultDetail.posterUrl },
                        rating = if (basePreview.rating.isBlank() || basePreview.rating == "0.0") {
                            resultDetail.rating
                        } else {
                            basePreview.rating
                        }
                    )
                } else {
                    basePreview
                }

                val (summary, reviewsList) = reviewsResult.getOrNull()
                    ?: (current.omniRating to current.reviews)

                current.copy(
                    isLoading = false,
                    detail = resultDetail,
                    mediaPreview = updatedPreview,
                    addedToListType = statusResult.getOrNull(),
                    omniRating = summary,
                    reviews = reviewsList,
                    error = detailResult.exceptionOrNull()?.message
                )
            }
        }
    }

    private fun loadReviewsAndRating(item: MediaPreview) {
        screenModelScope.launch {
            getMediaReviewsUseCase(item.id, item.mediaType, item.isMovie).onSuccess { (summary, reviewsList) ->
                mutableState.update {
                    it.copy(
                        omniRating = summary,
                        reviews = reviewsList
                    )
                }
            }
        }
    }
}
