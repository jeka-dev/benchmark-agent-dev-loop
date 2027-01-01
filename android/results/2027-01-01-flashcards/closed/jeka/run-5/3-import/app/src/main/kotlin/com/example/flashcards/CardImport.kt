package com.example.flashcards

/**
 * Returns the cards of a text which has one `question;answer` per line, in the order of the text.
 *
 * The lines that do not make a card are ignored, and so are those whose question, whatever the case,
 * is in [existingQuestions] or earlier in the text.
 */
fun newCardsFromText(text: String, existingQuestions: List<String>): List<Card> {
    val knownQuestions = existingQuestions.mapTo(HashSet()) { it.lowercase() }
    return text.lines()
        .filter { ';' in it }
        .mapNotNull { newCardOrNull(it.substringBefore(';'), it.substringAfter(';')) }
        .filter { knownQuestions.add(it.question.lowercase()) }
}

fun importedCountText(count: Int): String = "${cardCountText(count)} imported"
