package com.example.flashcards

/**
 * The cards to add for a text having one `question;answer` per line. Ignores the lines that are not a card, and
 * those whose question is already in [existing], or earlier in the text, whatever the case.
 */
fun cardsToImport(text: String, existing: List<Card>): List<Card> {
    val questions = existing.mapTo(mutableSetOf()) { it.question.uppercase() }
    return text.lines()
        .filter { ';' in it }
        .mapNotNull { newCard(it.substringBefore(';'), it.substringAfter(';')) }
        .filter { questions.add(it.question.uppercase()) }
}

fun importedText(count: Int): String = "${cardCountText(count)} imported"
