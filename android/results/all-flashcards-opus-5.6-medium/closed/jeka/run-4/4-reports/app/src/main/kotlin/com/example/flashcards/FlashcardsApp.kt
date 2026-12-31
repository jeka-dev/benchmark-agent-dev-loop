package com.example.flashcards

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Shows the review when there is one, the list of the cards otherwise. */
@Composable
fun FlashcardsApp(viewModel: FlashcardsViewModel) {
    val currentReview by viewModel.review.collectAsStateWithLifecycle()
    // Keeps the scroll position and the text being typed in the list during the review.
    val stateHolder = rememberSaveableStateHolder()

    val review = currentReview
    if (review == null) {
        stateHolder.SaveableStateProvider("list") { FlashcardsScreen(viewModel) }
    } else {
        BackHandler(onBack = viewModel::closeReview)
        ReviewScreen(
            review = review,
            onShowAnswer = viewModel::showAnswer,
            onKnown = viewModel::markKnown,
            onAgain = viewModel::markAgain,
            onBackToList = viewModel::closeReview,
        )
    }
}
