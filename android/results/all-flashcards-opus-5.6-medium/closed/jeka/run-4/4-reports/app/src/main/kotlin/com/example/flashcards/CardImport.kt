package com.example.flashcards

/**
 * Returns the cards to add for a shared text: one per line, as `question;answer`. Ignores the lines that are not a
 * card, and those whose question is already in [existingCards] or earlier in the text, whatever the case.
 */
fun cardsToImport(text: String, existingCards: List<Card>): List<Card> {
    val knownQuestions = existingCards.mapTo(mutableSetOf()) { it.question.ignoringCase() }
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCard(question = it.substringBefore(';'), answer = it.substringAfter(';')) }
        .filter { knownQuestions.add(it.question.ignoringCase()) }
        .toList()
}

fun importedCountLabel(count: Int): String = "${cardCountLabel(count)} imported"

/** Through the upper case first, for the letters that have several lower cases, as the Greek sigma. */
private fun String.ignoringCase() = uppercase().lowercase()
