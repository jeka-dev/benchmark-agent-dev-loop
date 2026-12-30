package com.example.flashcards

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class FlashcardsViewModel(private val store: CardStore) : ViewModel(store) {

    /** In the order they were added. */
    var cards: List<Card> by mutableStateOf(store.load())
        private set

    /** The review in progress or just finished, or null when the list is shown. */
    var review: Review? by mutableStateOf(null)
        private set

    /** Adds a card, unless its question or its answer is blank. Returns whether it was added. */
    fun add(question: String, answer: String): Boolean {
        if (question.isBlank() || answer.isBlank()) return false
        cards = cards + store.insert(question.trim(), answer.trim())
        return true
    }

    fun delete(card: Card) {
        store.delete(card.id)
        cards = cards.filter { it.id != card.id }
    }

    /** Does nothing when there is no card. */
    fun startReview() {
        if (cards.isNotEmpty()) review = Review(cards)
    }

    fun showAnswer() {
        review = review?.showAnswer()
    }

    fun markKnown() {
        review = review?.markKnown()
    }

    fun markAgain() {
        review = review?.markAgain()
    }

    fun closeReview() {
        review = null
    }
}
