package dev.sander212.omnimedia.features.review.presentation

import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.sander212.omnimedia.features.review.domain.usecase.GetMediaReviewsUseCase
import dev.sander212.omnimedia.features.review.domain.usecase.SubmitReviewUseCase
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class WriteReviewScreenModel(
    private val submitReviewUseCase: SubmitReviewUseCase,
    private val getMediaReviewsUseCase: GetMediaReviewsUseCase
) : StateScreenModel<WriteReviewState>(WriteReviewState()) {

    private var initializedMediaKey: String? = null
    private var userEditedRating = false
    private var userEditedText = false
    private var userEditedSpoilers = false

    fun onEvent(event: WriteReviewEvent) {
        when (event) {
            is WriteReviewEvent.OnInit -> {
                if (initializedMediaKey == event.mediaPreview.canonicalKey) return
                initializedMediaKey = event.mediaPreview.canonicalKey
                userEditedRating = false
                userEditedText = false
                userEditedSpoilers = false

                mutableState.update {
                    it.copy(
                        mediaPreview = event.mediaPreview,
                        releaseYear = event.releaseYear,
                        selectedRating = event.initialRating ?: 8,
                        reviewText = event.initialText ?: "",
                        containsSpoilers = event.initialSpoilers ?: false,
                        isLoadingExisting = event.initialRating == null && event.initialText == null
                    )
                }

                if (event.initialRating == null && event.initialText == null) {
                    screenModelScope.launch {
                        getMediaReviewsUseCase(
                            mediaId = event.mediaPreview.id,
                            mediaType = event.mediaPreview.mediaType,
                            isMovie = event.mediaPreview.isMovie
                        )
                            .onSuccess { (summary, _) ->
                                val existing = summary.currentUserReview
                                mutableState.update { current ->
                                    current.copy(
                                        isLoadingExisting = false,
                                        selectedRating = if (userEditedRating) {
                                            current.selectedRating
                                        } else {
                                            existing?.rating ?: summary.currentUserRating ?: 8
                                        },
                                        reviewText = if (userEditedText) {
                                            current.reviewText
                                        } else {
                                            existing?.text ?: ""
                                        },
                                        containsSpoilers = if (userEditedSpoilers) {
                                            current.containsSpoilers
                                        } else {
                                            existing?.containsSpoilers ?: false
                                        }
                                    )
                                }
                            }
                            .onFailure {
                                mutableState.update { it.copy(isLoadingExisting = false) }
                            }
                    }
                }
            }

            is WriteReviewEvent.OnRatingSelected -> {
                userEditedRating = true
                mutableState.update { it.copy(selectedRating = event.rating.coerceIn(1, 10)) }
            }

            is WriteReviewEvent.OnReviewTextChanged -> {
                if (event.text.length <= 1500) {
                    userEditedText = true
                    mutableState.update { it.copy(reviewText = event.text) }
                }
            }

            is WriteReviewEvent.OnToggleSpoilers -> {
                userEditedSpoilers = true
                mutableState.update { it.copy(containsSpoilers = event.containsSpoilers) }
            }

            is WriteReviewEvent.OnClearError -> {
                mutableState.update { it.copy(error = null) }
            }

            is WriteReviewEvent.OnPublishClicked -> {
                val currentState = mutableState.value
                if (currentState.isSubmitting) return
                val preview = currentState.mediaPreview ?: return

                mutableState.update { it.copy(isSubmitting = true, error = null) }
                screenModelScope.launch {
                    submitReviewUseCase(
                        mediaPreview = preview,
                        releaseYear = currentState.releaseYear,
                        rating = currentState.selectedRating,
                        text = currentState.reviewText.trim(),
                        containsSpoilers = currentState.containsSpoilers
                    ).fold(
                        onSuccess = {
                            mutableState.update {
                                it.copy(
                                    isSubmitting = false,
                                    isSuccess = true
                                )
                            }
                        },
                        onFailure = { err ->
                            mutableState.update {
                                it.copy(
                                    isSubmitting = false,
                                    error = err.message ?: "Error saving review"
                                )
                            }
                        }
                    )
                }
            }
        }
    }
}
