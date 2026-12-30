package com.example.flashcards

/**
 * The cards of a shared text, one per line, as `question;answer`. Ignores the lines that are not a card, and those whose
 * question is in [existing], or in a former card of the text, whatever the case.
 */
fun parseCards(text: String, existing: List<Card>): List<Card> {
    val questions = existing.mapTo(mutableSetOf()) { ignoringCase(it.question) }
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { newCard(question = it.substringBefore(';'), answer = it.substringAfter(';')) }
        .filter { questions.add(ignoringCase(it.question)) }
        .toList()
}

fun importText(count: Int): String = "${cardCountText(count)} imported"

// Both conversions are needed for letters with several lower cases, as the Greek sigma.
private fun ignoringCase(text: String) = text.lowercase().uppercase()
