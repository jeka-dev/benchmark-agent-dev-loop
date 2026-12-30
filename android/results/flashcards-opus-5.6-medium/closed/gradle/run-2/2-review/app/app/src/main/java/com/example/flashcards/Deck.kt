package com.example.flashcards

data class Card(val id: Long, val question: String, val answer: String)

/** The cards, in the order they were added, and the rules to change them. */
data class Deck(val cards: List<Card> = emptyList()) {

    /** The number of cards, in words. */
    val countLabel: String
        get() = if (cards.size == 1) "1 card" else "${cards.size} cards"

    /** Adds a card at the end, or returns this same deck when a text is blank. */
    fun add(question: String, answer: String): Deck {
        if (question.isBlank() || answer.isBlank()) return this
        val id = (cards.maxOfOrNull { it.id } ?: 0) + 1
        return Deck(cards + Card(id, question.trim(), answer.trim()))
    }

    fun delete(id: Long): Deck = Deck(cards.filterNot { it.id == id })
}
