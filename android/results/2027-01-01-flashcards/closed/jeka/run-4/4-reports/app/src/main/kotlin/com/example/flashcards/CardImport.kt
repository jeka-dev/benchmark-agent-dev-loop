package com.example.flashcards

/**
 * Returns the cards to add for a shared text, in its order: one per line `question;answer`.
 * Ignores the lines that are not a card, and those whose question is in [existingQuestions] or earlier in the text.
 */
fun cardsToImport(text: String, existingQuestions: List<String>): List<Flashcard> {
    val knownQuestions = existingQuestions.mapTo(HashSet(), ::ignoringCase)
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { flashcardOf(it.substringBefore(';'), it.substringAfter(';')) }
        .filter { knownQuestions.add(ignoringCase(it.question)) }
        .toList()
}

fun importedText(count: Int): String = "${cardCountText(count)} imported"

/** Both conversions are needed: some letters have several lower cases, as the Greek sigma. */
private fun ignoringCase(text: String): String = text.uppercase().lowercase()
