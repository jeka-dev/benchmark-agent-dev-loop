package com.example.flashcards

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

data class Card(val id: Long, val question: String, val answer: String)

/** Where the cards are kept between two runs of the application. */
interface CardStore {
    /** All the cards, in the order they were added. */
    fun load(): List<Card>

    fun insert(question: String, answer: String): Card

    fun delete(id: Long)
}

/** The rules of the application, free of any Android dependency. */
class Deck(private val store: CardStore) {

    /** The cards, in the order they were added. */
    var cards: List<Card> by mutableStateOf(store.load())
        private set

    /** Adds a card, unless a side is blank. Returns whether the card was added. */
    fun add(question: String, answer: String): Boolean {
        if (question.isBlank() || answer.isBlank()) return false
        cards = cards + store.insert(question.trim(), answer.trim())
        return true
    }

    fun delete(id: Long) {
        store.delete(id)
        cards = cards.filterNot { it.id == id }
    }
}

fun cardCountLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"
