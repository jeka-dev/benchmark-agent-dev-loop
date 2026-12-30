package com.example.flashcards

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue

/** Shows the list of the cards, or the review when one is in progress. */
@Composable
fun FlashcardsApp(
    deck: Deck,
    onAdd: (question: String, answer: String) -> Boolean,
    onDelete: (Card) -> Unit,
) {
    var review by rememberSaveable(stateSaver = reviewSaver(deck)) { mutableStateOf(null) }
    // Keeps the texts being typed and the scroll position of the list during a review.
    val screens = rememberSaveableStateHolder()

    val currentReview = review
    if (currentReview == null) {
        screens.SaveableStateProvider("list") {
            DeckScreen(deck, onAdd, onDelete, onReview = { review = Review.of(deck) })
        }
    } else {
        BackHandler { review = null }
        ReviewScreen(
            review = currentReview,
            onShowAnswer = { review = review?.showAnswer() },
            onKnown = { review = review?.known() },
            onAgain = { review = review?.again() },
            onBackToList = { review = null },
        )
    }
}

/** Saves the ids of the cards only: their texts are in [deck], which a review does not change. */
private fun reviewSaver(deck: Deck): Saver<Review?, Any> = listSaver(
    save = { review ->
        if (review == null) {
            emptyList()
        } else {
            listOf(
                review.queue.map { it.id }.toLongArray(),
                review.index,
                review.againCount,
                review.answerShown,
            )
        }
    },
    restore = { saved ->
        val cards = deck.cards.associateBy { it.id }
        Review(
            queue = (saved[0] as LongArray).map { cards.getValue(it) },
            index = saved[1] as Int,
            againCount = saved[2] as Int,
            answerShown = saved[3] as Boolean,
        )
    },
)
