package com.example.flashcards

/**
 * Returns the cards to add for a shared [text], in its order. Each line is a card, as `question;answer`.
 *
 * The lines that are not a card are ignored, and those whose question is in [existingQuestions], or earlier in the text.
 */
fun cardsToImport(text: String, existingQuestions: List<String>): List<Card> {
    val knownQuestions = existingQuestions.mapTo(mutableSetOf(), ::ignoringCase)
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCard(question = it.substringBefore(';'), answer = it.substringAfter(';')) }
        .filter { knownQuestions.add(ignoringCase(it.question)) }
        .toList()
}

fun importLabel(count: Int): String = "${cardCountLabel(count)} imported"

/** Both conversions are needed for the letters that have several forms in one case, such as the Greek sigma. */
private fun ignoringCase(question: String): String = question.lowercase().uppercase()
