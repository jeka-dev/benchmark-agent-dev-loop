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

    /** How many cards the last import added, or null once the user has done something else. */
    var importedCount: Int? by mutableStateOf(null)
        private set

    /** Adds a card, unless its question or its answer is blank. Returns whether it was added. */
    fun add(question: String, answer: String): Boolean {
        if (question.isBlank() || answer.isBlank()) return false
        cards = cards + store.insert(listOf(CardDraft(question.trim(), answer.trim())))
        importedCount = null
        return true
    }

    /** Adds the cards of a shared text, and shows the list, even during a review. */
    fun importCards(text: String) {
        val added = store.insert(parseCards(text, cards.map { it.question }))
        cards = cards + added
        importedCount = added.size
        review = null
    }

    fun delete(card: Card) {
        store.delete(card.id)
        cards = cards.filter { it.id != card.id }
        importedCount = null
    }

    /** Does nothing when there is no card. */
    fun startReview() {
        if (cards.isEmpty()) return
        review = Review(cards)
        importedCount = null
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
