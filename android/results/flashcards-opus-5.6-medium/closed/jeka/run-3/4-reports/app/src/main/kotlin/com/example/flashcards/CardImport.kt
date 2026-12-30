package com.example.flashcards

/**
 * Reads the cards of a shared text: one per line, the question before the first `;`, the answer after it.
 * Ignores the lines that are not a card, and those whose question, whatever the case, is in [existingQuestions]
 * or belongs to a card read earlier in the text.
 */
fun parseSharedCards(text: String, existingQuestions: Collection<String>): List<Card> {
    val knownQuestions = existingQuestions.mapTo(HashSet()) { it.uppercase() }
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { line -> createCard(line.substringBefore(';'), line.substringAfter(';')) }
        .filter { card -> knownQuestions.add(card.question.uppercase()) }
        .toList()
}

fun importedLabel(count: Int): String = "${cardCountLabel(count)} imported"
