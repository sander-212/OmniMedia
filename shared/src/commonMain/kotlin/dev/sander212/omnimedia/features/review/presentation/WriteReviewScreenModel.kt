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

    fun onEvent(event: WriteReviewEvent) {
        when (event) {
            is WriteReviewEvent.OnInit -> {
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
                        getMediaReviewsUseCase(event.mediaPreview.id, event.mediaPreview.mediaType)
                            .onSuccess { (summary, _) ->
                                val existing = summary.currentUserReview
                                mutableState.update {
                                    it.copy(
                                        isLoadingExisting = false,
                                        selectedRating = existing?.rating ?: summary.currentUserRating ?: 8,
                                        reviewText = existing?.text ?: "",
                                        containsSpoilers = existing?.containsSpoilers ?: false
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
                mutableState.update { it.copy(selectedRating = event.rating.coerceIn(1, 10)) }
            }

            is WriteReviewEvent.OnReviewTextChanged -> {
                if (event.text.length <= 1500) {
                    mutableState.update { it.copy(reviewText = event.text) }
                }
            }

            is WriteReviewEvent.OnToggleSpoilers -> {
                mutableState.update { it.copy(containsSpoilers = event.containsSpoilers) }
            }

            is WriteReviewEvent.OnClearError -> {
                mutableState.update { it.copy(error = null) }
            }

            is WriteReviewEvent.OnPublishClicked -> {
                val currentState = mutableState.value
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
