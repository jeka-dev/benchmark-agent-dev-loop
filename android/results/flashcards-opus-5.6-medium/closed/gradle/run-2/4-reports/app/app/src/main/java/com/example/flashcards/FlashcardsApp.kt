package com.example.flashcards

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder

/** Shows the list of the cards, or the review when one is in progress. */
@Composable
fun FlashcardsApp(state: FlashcardsState) {
    // Keeps the texts being typed and the scroll position of the list during a review.
    val screens = rememberSaveableStateHolder()

    val review = state.review
    if (review == null) {
        screens.SaveableStateProvider("list") {
            DeckScreen(
                deck = state.deck,
                importedCount = state.importedCount,
                onAdd = state::add,
                onDelete = state::delete,
                onReview = state::startReview,
            )
        }
    } else {
        BackHandler(onBack = state::leaveReview)
        ReviewScreen(
            review = review,
            onShowAnswer = state::showAnswer,
            onKnown = state::markKnown,
            onAgain = state::markAgain,
            onBackToList = state::leaveReview,
        )
    }
}
