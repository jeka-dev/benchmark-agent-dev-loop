package com.example.flashcards

/**
 * Reads the cards of a shared text: one per line, as `question;answer`. The lines that are not a card are ignored,
 * and those whose question is in [existingQuestions], or earlier in the text, whatever the case.
 */
fun cardsToImport(text: String, existingQuestions: List<String>): List<Card> {
    val knownQuestions = existingQuestions.mapTo(HashSet(), ::ignoringCase)
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCard(question = it.substringBefore(';'), answer = it.substringAfter(';')) }
        .filter { knownQuestions.add(ignoringCase(it.question)) }
        .toList()
}

/** The result of an import, as shown to the user. */
fun importedCountText(count: Int): String = "${cardCountText(count)} imported"

// Both conversions are needed: some letters, as the Greek sigma, have two lower cases.
private fun ignoringCase(question: String) = question.uppercase().lowercase()
