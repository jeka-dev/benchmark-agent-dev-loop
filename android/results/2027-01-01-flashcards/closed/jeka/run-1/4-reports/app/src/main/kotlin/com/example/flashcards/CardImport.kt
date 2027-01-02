package com.example.flashcards

/**
 * The cards to add for a text shared by another application, with one `question;answer` per line.
 * The lines that are not a card, or whose question is already known, are ignored.
 */
fun cardsToImport(text: String, existingCards: List<Card>): List<Card> {
    val knownQuestions = existingCards.mapTo(mutableSetOf()) { caseInsensitiveKey(it.question) }
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCard(it.substringBefore(';'), it.substringAfter(';')) }
        .filter { knownQuestions.add(caseInsensitiveKey(it.question)) }
        .toList()
}

/** Both conversions are needed for the letters with several forms in one case, such as the Greek sigma. */
private fun caseInsensitiveKey(question: String) = question.lowercase().uppercase()

fun importedCountLabel(count: Int): String = "${cardCountLabel(count)} imported"
