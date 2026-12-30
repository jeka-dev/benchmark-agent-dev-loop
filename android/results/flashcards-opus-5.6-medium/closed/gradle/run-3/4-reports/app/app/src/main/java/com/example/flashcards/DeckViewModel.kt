package com.example.flashcards

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle

class DeckViewModel(
    application: Application,
    private val savedState: SavedStateHandle,
) : AndroidViewModel(application) {

    private val store = CardStore(application)

    var deck by mutableStateOf(Deck(store.load()))
        private set

    /** How many cards the last import added, or null once the user has gone on to something else. */
    var importedCount by mutableStateOf<Int?>(null)
        private set

    /** The review in progress, or null when the list is shown. */
    var review by mutableStateOf(restoreReview())
        private set

    fun add(question: String, answer: String) {
        val updated = deck.add(question, answer)
        if (updated == deck) return
        store.insert(updated.cards.takeLast(1))
        deck = updated
        importedCount = null
    }

    /** Adds the cards of a shared text, and shows the list. */
    fun import(text: String) {
        val updated = deck.import(text)
        val count = updated.cards.size - deck.cards.size
        store.insert(updated.cards.takeLast(count))
        deck = updated
        importedCount = count
        closeReview()
    }

    fun delete(id: Long) {
        store.delete(id)
        deck = deck.delete(id)
        importedCount = null
    }

    fun startReview() {
        importedCount = null
        updateReview(deck.startReview())
    }

    fun showAnswer() = updateReview(review?.showAnswer())

    fun markKnown() = updateReview(review?.markKnown())

    fun markAgain() = updateReview(review?.markAgain())

    fun closeReview() = updateReview(null)

    override fun onCleared() = store.close()

    private fun updateReview(updated: Review?) {
        review = updated
        // Only the ids of the cards: the size of the saved state is limited.
        savedState[QUEUE] = updated?.queue?.map { it.id }?.toLongArray()
        savedState[INDEX] = updated?.index
        savedState[AGAIN] = updated?.again
        savedState[ANSWER_SHOWN] = updated?.isAnswerShown
    }

    /** Finds the review again when Android stopped the application in the background. */
    private fun restoreReview(): Review? {
        val ids = savedState.get<LongArray>(QUEUE) ?: return null
        val cards = deck.cards.associateBy { it.id }
        return Review(
            queue = ids.map { cards[it] ?: return null },
            index = savedState[INDEX] ?: return null,
            again = savedState[AGAIN] ?: return null,
            isAnswerShown = savedState[ANSWER_SHOWN] ?: return null,
        )
    }

    private companion object {
        const val QUEUE = "review_queue"
        const val INDEX = "review_index"
        const val AGAIN = "review_again"
        const val ANSWER_SHOWN = "review_answer_shown"
    }
}
