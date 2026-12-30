package com.example.flashcards

/**
 * The cards to add for a shared text, in its order: one for each line written `question;answer`.
 * The other lines are ignored, as those whose question is already known, whatever the case.
 */
fun cardsToImport(text: String, existingQuestions: Collection<String>): List<Card> {
    val questions = existingQuestions.toSortedSet(String.CASE_INSENSITIVE_ORDER)
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCard(question = it.substringBefore(';'), answer = it.substringAfter(';')) }
        .filter { questions.add(it.question) }
        .toList()
}

fun importedLabel(count: Int): String = "${cardCountLabel(count)} imported"
