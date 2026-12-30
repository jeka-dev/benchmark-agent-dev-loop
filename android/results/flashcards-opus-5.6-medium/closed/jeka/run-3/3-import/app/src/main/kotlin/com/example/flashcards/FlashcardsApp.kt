package com.example.flashcards

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue

/** Shows the review when there is one in progress, else the list. */
@Composable
fun FlashcardsApp(
    cards: List<Card>?,
    lastImport: ImportResult?,
    onAdd: (String, String) -> Boolean,
    onDelete: (Card) -> Unit,
    onReviewStarted: () -> Unit,
) {
    var review by rememberSaveable(stateSaver = ReviewSaver) { mutableStateOf(null) }
    // Keeps what is typed in the list, and its scroll position, during a review
    val stateHolder = rememberSaveableStateHolder()

    // The result of an import is shown in the list, even if a review was in progress
    LaunchedEffect(lastImport) {
        if (lastImport != null) review = null
    }

    val current = review
    if (current == null) {
        stateHolder.SaveableStateProvider("list") {
            CardsScreen(
                cards = cards,
                importedCount = lastImport?.count,
                onAdd = onAdd,
                onDelete = onDelete,
                onReview = {
                    review = startReview(cards.orEmpty())
                    onReviewStarted()
                },
            )
        }
    } else {
        BackHandler { review = null }
        ReviewScreen(
            review = current,
            card = cards?.find { it.id == current.currentCardId },
            onChange = { review = it },
            onBackToList = { review = null },
        )
    }
}

/** Keeps the review when Android recreates the activity, for example when the phone is rotated. */
private val ReviewSaver = Saver<Review?, LongArray>(
    save = { review ->
        review?.run {
            longArrayOf(index.toLong(), if (answerShown) 1 else 0, againCount.toLong()) + queue
        }
    },
    restore = { saved ->
        Review(
            queue = saved.drop(3),
            index = saved[0].toInt(),
            answerShown = saved[1] == 1L,
            againCount = saved[2].toInt(),
        )
    },
)
