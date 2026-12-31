package com.example.flashcards

/**
 * Returns the cards of a shared text, in its order: one per line, as `question;answer`.
 * The other lines are ignored, and so are the questions already known, or found earlier in the text, whatever the case.
 */
fun cardsToImport(text: String, existingQuestions: List<String>): List<Card> {
    val questions = sortedSetOf(String.CASE_INSENSITIVE_ORDER).apply { addAll(existingQuestions) }
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCardOrNull(question = it.substringBefore(';'), answer = it.substringAfter(';')) }
        .filter { questions.add(it.question) }
        .toList()
}

fun importedText(count: Int): String = "${cardCountText(count)} imported"
