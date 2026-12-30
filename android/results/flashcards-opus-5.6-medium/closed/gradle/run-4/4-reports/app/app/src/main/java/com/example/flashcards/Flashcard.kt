package com.example.flashcards

/** What the user typed for a card, before it is stored. */
data class CardDraft(val question: String, val answer: String)

/** A stored card. Two cards may have the same question: only [id] identifies a card. */
data class Flashcard(val id: Long, val question: String, val answer: String)

/** Returns the card to add, with its texts trimmed, or null when one of them is blank. */
fun cardDraftOf(question: String, answer: String): CardDraft? {
    val draft = CardDraft(question.trim(), answer.trim())
    return draft.takeIf { it.question.isNotEmpty() && it.answer.isNotEmpty() }
}

/** The number of cards, as shown on the screen. */
fun cardCountText(count: Int): String = if (count == 1) "1 card" else "$count cards"
