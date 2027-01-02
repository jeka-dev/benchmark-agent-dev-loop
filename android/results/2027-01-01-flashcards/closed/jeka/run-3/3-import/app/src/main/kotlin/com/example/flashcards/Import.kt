package com.example.flashcards

/**
 * Returns the cards to add for a shared text, where each line is `question;answer`.
 * Ignores the lines that are not a card, and those whose question is already known, whatever the case.
 */
fun parseCards(text: String, existingQuestions: Collection<String>): List<Card> {
    val questions = existingQuestions.toSortedSet(String.CASE_INSENSITIVE_ORDER)
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCard(question = it.substringBefore(';'), answer = it.substringAfter(';')) }
        .filter { questions.add(it.question) }
        .toList()
}

fun importedLabel(count: Int): String = "${cardCountLabel(count)} imported"
