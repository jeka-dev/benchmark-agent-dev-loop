package com.example.flashcards

/**
 * Reads the cards of a shared text: one per line, as `question;answer`.
 * Ignores the lines that are not a card, and those whose question is already known, whatever the case.
 */
fun parseCards(text: String, existingQuestions: List<String>): List<Card> {
    val knownQuestions = existingQuestions.mapTo(mutableSetOf()) { it.lowercase() }
    return text.lineSequence()
        .mapNotNull { line -> newCard(line.substringBefore(';'), line.substringAfter(';', "")) }
        .filter { card -> knownQuestions.add(card.question.lowercase()) }
        .toList()
}

fun importedLabel(count: Int): String = "${cardCountLabel(count)} imported"
