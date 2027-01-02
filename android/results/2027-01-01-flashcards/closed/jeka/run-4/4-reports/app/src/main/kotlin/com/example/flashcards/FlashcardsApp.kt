package com.example.flashcards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Shows the review if there is one, the list of the cards otherwise. */
@Composable
fun FlashcardsApp(viewModel: FlashcardsViewModel) {
    val review by viewModel.review.collectAsStateWithLifecycle()
    // Keeps the scroll position and the texts being typed in the list during a review
    val stateHolder = rememberSaveableStateHolder()

    when (val current = review) {
        null -> stateHolder.SaveableStateProvider("list") { FlashcardsScreen(viewModel) }
        else -> ReviewScreen(current, onChange = viewModel::updateReview, onClose = viewModel::closeReview)
    }
}
