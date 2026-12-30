package com.example.flashcards

data class Card(val id: Long, val question: String, val answer: String)

/** The rules of the application: an immutable list of cards, in the order they were added. */
data class Deck(val cards: List<Card> = emptyList()) {

    /** `0 cards`, `1 card`, `2 cards`... */
    val countLabel: String
        get() = if (cards.size == 1) "1 card" else "${cards.size} cards"

    /** Adds a card, trimmed, at the end. The deck is unchanged when one of the texts is blank. */
    fun add(question: String, answer: String): Deck {
        if (!isValid(question, answer)) return this
        val id = (cards.maxOfOrNull { it.id } ?: 0) + 1
        return Deck(cards + Card(id, question.trim(), answer.trim()))
    }

    fun delete(id: Long): Deck = Deck(cards.filterNot { it.id == id })

    /** A review of all the cards, or null when there is none. */
    fun startReview(): Review? = if (cards.isEmpty()) null else Review(cards)

    companion object {
        fun isValid(question: String, answer: String): Boolean =
            question.isNotBlank() && answer.isNotBlank()
    }
}
