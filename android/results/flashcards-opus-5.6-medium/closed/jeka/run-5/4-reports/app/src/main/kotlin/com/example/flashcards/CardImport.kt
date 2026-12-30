package com.example.flashcards

/**
 * Reads the cards of a shared text: one per line, as `question;answer`. Ignores the lines that are not a card,
 * and those whose question is in [existingQuestions] or earlier in the text, whatever the case.
 */
fun parseSharedCards(text: String, existingQuestions: List<String>): List<Card> {
    val knownQuestions = existingQuestions.mapTo(mutableSetOf(), ::ignoringCase)
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { createCard(it.substringBefore(';'), it.substringAfter(';')) }
        .filter { knownQuestions.add(ignoringCase(it.question)) }
        .toList()
}

fun importLabel(count: Int): String = "${cardCountLabel(count)} imported"

/** Both conversions are needed: some letters, as the Greek sigma, have two lower cases for one upper case. */
private fun ignoringCase(question: String): String = question.uppercase().lowercase()
