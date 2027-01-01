package com.example.flashcards

/** Creates a card from what the user typed, or returns null if the question or the answer is blank. */
fun newCard(question: String, answer: String): Card? {
    val card = Card(question = question.trim(), answer = answer.trim())
    return card.takeIf { it.question.isNotEmpty() && it.answer.isNotEmpty() }
}

fun cardCountLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"
