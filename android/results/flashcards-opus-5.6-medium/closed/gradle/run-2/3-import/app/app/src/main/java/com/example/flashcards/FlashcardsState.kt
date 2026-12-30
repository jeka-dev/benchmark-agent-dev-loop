package com.example.flashcards

import android.os.Bundle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What the application shows. The cards are kept in [store], the rest in the instance state. */
class FlashcardsState(private val store: DeckStore, savedState: Bundle?) {

    var deck by mutableStateOf(store.load())
        private set

    /** The review in progress, or null when the list is shown. */
    var review by mutableStateOf(savedState?.let(::restoreReview))
        private set

    /** How many cards the last import added, until the user does something else. */
    var importedCount by mutableStateOf(
        savedState?.takeIf { it.containsKey(IMPORTED) }?.getInt(IMPORTED),
    )
        private set

    /** Returns whether the card was added. */
    fun add(question: String, answer: String): Boolean {
        val added = change(deck.add(question, answer))
        if (added) importedCount = null
        return added
    }

    fun delete(card: Card) {
        change(deck.delete(card.id))
        importedCount = null
    }

    /** Adds the cards of [text], and shows the list even if a review was in progress. */
    fun import(text: String) {
        val previousSize = deck.cards.size
        change(deck.import(text))
        importedCount = deck.cards.size - previousSize
        review = null
    }

    fun startReview() {
        review = Review.of(deck) ?: return
        importedCount = null
    }

    fun showAnswer() {
        review = review?.showAnswer()
    }

    fun markKnown() {
        review = review?.known()
    }

    fun markAgain() {
        review = review?.again()
    }

    fun leaveReview() {
        review = null
    }

    fun saveTo(state: Bundle) {
        importedCount?.let { state.putInt(IMPORTED, it) }
        review?.let {
            // The ids are enough: the texts are in the deck, which a review does not change.
            state.putLongArray(REVIEW_QUEUE, it.queue.map(Card::id).toLongArray())
            state.putInt(REVIEW_INDEX, it.index)
            state.putInt(REVIEW_AGAIN, it.againCount)
            state.putBoolean(REVIEW_ANSWER_SHOWN, it.answerShown)
        }
    }

    private fun restoreReview(state: Bundle): Review? {
        val ids = state.getLongArray(REVIEW_QUEUE) ?: return null
        val cards = deck.cards.associateBy { it.id }
        return Review(
            queue = ids.map { cards.getValue(it) },
            index = state.getInt(REVIEW_INDEX),
            againCount = state.getInt(REVIEW_AGAIN),
            answerShown = state.getBoolean(REVIEW_ANSWER_SHOWN),
        )
    }

    /** Shows and saves [newDeck]. Returns whether it differs from the current one. */
    private fun change(newDeck: Deck): Boolean {
        if (newDeck == deck) return false
        store.save(newDeck)
        deck = newDeck
        return true
    }

    private companion object {
        const val IMPORTED = "imported"
        const val REVIEW_QUEUE = "review_queue"
        const val REVIEW_INDEX = "review_index"
        const val REVIEW_AGAIN = "review_again"
        const val REVIEW_ANSWER_SHOWN = "review_answer_shown"
    }
}
