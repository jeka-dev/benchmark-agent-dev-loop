package com.example.flashcards

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue

/**
 * Shows the list of the cards, or the review when there is one in progress.
 *
 * @param cards null while they are being loaded
 */
@Composable
fun FlashcardsApp(cards: List<Card>?, onAdd: (Card) -> Unit, onDelete: (Card) -> Unit) {
    var review by rememberSaveable(stateSaver = ReviewSaver) { mutableStateOf<Review?>(null) }
    // Keeps what is typed in the list, and its scroll position, during the review
    val stateHolder = rememberSaveableStateHolder()

    val savedReview = review
    if (savedReview == null) {
        stateHolder.SaveableStateProvider("list") {
            CardListScreen(
                cards = cards,
                onAdd = onAdd,
                onDelete = onDelete,
                onReview = { review = startReview(cards.orEmpty()) },
            )
        }
    } else {
        BackHandler { review = null }
        if (cards != null) {
            val cardsById = cards.associateBy { it.id }
            val current = savedReview.withoutDeleted(cardsById.keys)
            // Starts from the latest state, not from the displayed one: two taps can come before the next display
            fun update(change: (Review) -> Review) {
                review = review?.let { change(it.withoutDeleted(cardsById.keys)) }
            }
            ReviewScreen(
                review = current,
                card = current.currentId?.let(cardsById::get),
                onShowAnswer = { update(Review::showAnswer) },
                onKnown = { update(Review::markKnown) },
                onAgain = { update(Review::markAgain) },
                onBackToList = { review = null },
            )
        }
    }
}

private val ReviewSaver = listSaver<Review?, Any>(
    save = { review ->
        review?.run { listOf(queue.toLongArray(), index, answerShown, knownCount, againCount) }.orEmpty()
    },
    restore = { saved ->
        Review(
            queue = (saved[0] as LongArray).toList(),
            index = saved[1] as Int,
            answerShown = saved[2] as Boolean,
            knownCount = saved[3] as Int,
            againCount = saved[4] as Int,
        )
    },
)
