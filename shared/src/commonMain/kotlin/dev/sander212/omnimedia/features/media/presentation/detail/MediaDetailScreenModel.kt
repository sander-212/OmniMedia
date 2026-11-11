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
                val isSameItem = state.value.mediaPreview?.id == event.item.id && state.value.detail != null
                if (isSameItem) {
                    loadReviewsAndRating(event.item)
                    return
                }

                screenModelScope.launch {
                    mutableState.update { it.copy(isLoading = true, mediaPreview = event.item, error = null) }

                    val detailJob = launch {
                        getMediaDetailUseCase(event.item.id, event.item.isMovie).fold(
                            onSuccess = { resultDetail ->
                                mutableState.update { state ->
                                    val currentPreview = state.mediaPreview ?: event.item
                                    val updatedPreview = currentPreview.copy(
                                        title = currentPreview.title.ifBlank { resultDetail.title },
                                        posterUrl = currentPreview.posterUrl.ifBlank { resultDetail.posterUrl },
                                        rating = if (currentPreview.rating.isBlank() || currentPreview.rating == "0.0") {
                                            resultDetail.rating
                                        } else {
                                            currentPreview.rating
                                        }
                                    )
                                    state.copy(
                                        detail = resultDetail,
                                        mediaPreview = updatedPreview
                                    )
                                }
                            },
                            onFailure = { error ->
                                mutableState.update { it.copy(error = error.message) }
                            }
                        )
                    }

                    val statusJob = launch {
                        checkMediaListStatusUseCase(event.item.id).fold(
                            onSuccess = { listType ->
                                mutableState.update { it.copy(addedToListType = listType) }
                            },
                            onFailure = { }
                        )
                    }

                    val reviewsJob = launch {
                        getMediaReviewsUseCase(event.item.id, event.item.mediaType).onSuccess { (summary, reviewsList) ->
                            mutableState.update {
                                it.copy(
                                    omniRating = summary,
                                    reviews = reviewsList
                                )
                            }
                        }
                    }

                    detailJob.join()
                    statusJob.join()
                    reviewsJob.join()
                    mutableState.update { it.copy(isLoading = false) }
                }
            }

            is MediaDetailEvent.OnRefreshReviews -> {
                val item = state.value.mediaPreview ?: return
                loadReviewsAndRating(item)
            }

            is MediaDetailEvent.SetAddSheetVisibility -> {
                mutableState.update { it.copy(isAddSheetVisible = event.isVisible) }
            }

            is MediaDetailEvent.OnConfirmAddToList -> {
                mutableState.update { it.copy(isAddingToList = true) }
                screenModelScope.launch {
                    val item = state.value.mediaPreview ?: return@launch
                    addMediaToListUseCase(item, event.listType).fold(
                        onSuccess = {
                            if (event.listType == LibraryListType.PLAN_TO_WATCH &&
                                (state.value.omniRating.currentUserRating != null || state.value.omniRating.currentUserReview != null)
                            ) {
                                removeUserReviewUseCase(item.id, item.mediaType)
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
                val currentList = state.value.addedToListType
                val canRate = currentList == LibraryListType.WATCHED ||
                        currentList == LibraryListType.FAVORITES ||
                        currentList == LibraryListType.DROPPED
                if (!canRate) return

                val item = state.value.mediaPreview ?: return
                val releaseYear = state.value.detail?.releaseYear ?: ""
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
                        reviewAuthorId = review.userId
                    ).onSuccess { updatedReview ->
                        mutableState.update { current ->
                            current.copy(
                                reviews = current.reviews.map { item ->
                                    if (item.userId == updatedReview.userId) updatedReview else item
                                }
                            )
                        }
                    }
                }
            }

            is MediaDetailEvent.OnDeleteOwnReview -> {
                val item = state.value.mediaPreview ?: return
                mutableState.update { current ->
                    current.copy(
                        reviews = current.reviews.filterNot { it.isOwnReview },
                        omniRating = current.omniRating.copy(
                            currentUserReview = current.omniRating.currentUserReview?.copy(text = "", containsSpoilers = false)
                        )
                    )
                }
                screenModelScope.launch {
                    removeUserReviewUseCase.deleteReviewTextOnly(item.id, item.mediaType)
                    loadReviewsAndRating(item)
                }
            }

            is MediaDetailEvent.OnRemoveFromList -> {
                mutableState.update { it.copy(isAddSheetVisible = false, isAddingToList = true) }
                screenModelScope.launch {
                    val item = state.value.mediaPreview ?: return@launch
                    removeMediaFromListUseCase(item.id).fold(
                        onSuccess = {
                            removeUserReviewUseCase(item.id, item.mediaType)
                            loadReviewsAndRating(item)
                            mutableState.update {
                                it.copy(
                                    isAddingToList = false,
                                    addedToListType = null,
                                    omniRating = it.omniRating.copy(
                                        currentUserRating = null,
                                        currentUserReview = null
                                    ),
                                    addSuccessMessage = "Видалено зі списку"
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

    private fun loadReviewsAndRating(item: MediaPreview) {
        screenModelScope.launch {
            getMediaReviewsUseCase(item.id, item.mediaType).onSuccess { (summary, reviewsList) ->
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
