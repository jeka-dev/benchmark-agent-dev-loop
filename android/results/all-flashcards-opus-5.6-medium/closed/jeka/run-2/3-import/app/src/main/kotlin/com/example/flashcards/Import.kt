package com.example.flashcards

/**
 * Returns the cards to add for a text where each line is `question;answer`, in the order of the text.
 * Ignores the lines that are not a card, and those whose question is in [existingQuestions] or earlier in the text.
 */
fun cardsToImport(text: String, existingQuestions: List<String>): List<Card> {
    val knownQuestions = existingQuestions.mapTo(HashSet(), ::ignoringCase)
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { line -> newCard(question = line.substringBefore(';'), answer = line.substringAfter(';')) }
        .filter { card -> knownQuestions.add(ignoringCase(card.question)) }
        .toList()
}

fun importedLabel(count: Int): String = "${cardCountLabel(count)} imported"

/** Two texts give the same result when `equals(ignoreCase = true)`. Lowercase alone is not enough: Greek has two sigmas. */
private fun ignoringCase(text: String): String =
    text.map { it.uppercaseChar().lowercaseChar() }.joinToString("")
