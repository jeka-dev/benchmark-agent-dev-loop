package com.example.flashcards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

/** Shows the review in progress if there is one, the list of the cards otherwise. */
@Composable
fun FlashcardsApp(viewModel: CardsViewModel = viewModel()) {
    val review by viewModel.review.collectAsStateWithLifecycle()
    // Keeps what is typed in the list, and its scroll position, during a review
    val screens = rememberSaveableStateHolder()

    when (val current = review) {
        null -> screens.SaveableStateProvider("list") { CardsScreen(viewModel) }
        else -> ReviewScreen(
            review = current,
            onShowAnswer = viewModel::showAnswer,
            onKnown = viewModel::markKnown,
            onAgain = viewModel::markAgain,
            onClose = viewModel::closeReview,
        )
    }
}
