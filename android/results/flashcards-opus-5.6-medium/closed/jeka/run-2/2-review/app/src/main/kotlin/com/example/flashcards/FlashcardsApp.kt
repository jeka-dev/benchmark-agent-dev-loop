package com.example.flashcards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** The list of the cards, or the review when there is one in progress. */
@Composable
fun FlashcardsApp(viewModel: CardsViewModel) {
    val review by viewModel.review.collectAsStateWithLifecycle()
    // Keeps what is typed in the form, and the scroll position, during a review.
    val listState = rememberSaveableStateHolder()

    when (val current = review) {
        null -> listState.SaveableStateProvider("list") { CardsScreen(viewModel) }
        else -> ReviewScreen(current, onChange = viewModel::updateReview, onClose = viewModel::closeReview)
    }
}
