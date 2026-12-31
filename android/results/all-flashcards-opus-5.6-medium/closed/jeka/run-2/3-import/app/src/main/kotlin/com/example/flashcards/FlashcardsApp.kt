package com.example.flashcards

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/** Shows the list of the cards, or the review when there is one in progress. */
@Composable
fun FlashcardsApp(viewModel: CardsViewModel) {
    val cards by viewModel.cards.collectAsStateWithLifecycle()
    val importedCount by viewModel.importedCount.collectAsStateWithLifecycle()
    var review by rememberSaveable { mutableStateOf<Review?>(null) }
    // Keeps what is typed and the scroll position of the list during a review
    val stateHolder = rememberSaveableStateHolder()

    // The result of an import is shown on the list
    LaunchedEffect(importedCount) {
        if (importedCount != null) review = null
    }

    val currentReview = review
    if (currentReview == null) {
        stateHolder.SaveableStateProvider("list") {
            CardsScreen(
                cards = cards,
                importedCount = importedCount,
                onAdd = viewModel::add,
                onDelete = viewModel::delete,
                onReview = {
                    viewModel.clearImportedCount()
                    review = startReview(cards.orEmpty())
                },
            )
        }
    } else {
        BackHandler { review = null }

        // Null after the process was restarted, until the cards are loaded
        val loadedCards = cards ?: return
        val card = loadedCards.find { it.id == currentReview.currentCardId }
        if (card == null && currentReview.currentCardId != null) {
            // The review was started while this card was being deleted
            LaunchedEffect(loadedCards) { review = startReview(loadedCards) }
        } else {
            ReviewScreen(
                review = currentReview,
                card = card,
                onShowAnswer = { review = review?.showAnswer() },
                onKnown = { review = review?.markKnown() },
                onAgain = { review = review?.markAgain() },
                onBackToList = { review = null },
            )
        }
    }
}
