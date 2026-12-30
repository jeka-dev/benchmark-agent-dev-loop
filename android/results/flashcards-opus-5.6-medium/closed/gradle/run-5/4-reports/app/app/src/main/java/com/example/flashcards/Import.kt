package com.example.flashcards

/** The two sides of a card which is not in the list yet. */
data class NewCard(val question: String, val answer: String)

/**
 * The cards to add from a shared text, in its order: one per line such as `question;answer`.
 * Ignores the lines without a `;` or with a blank side, and the questions already met, whatever
 * the case, in [existing] or earlier in the text.
 */
fun parseCards(text: String, existing: List<Card>): List<NewCard> {
    val questions = existing.mapTo(HashSet()) { ignoringCase(it.question) }
    return text.lineSequence()
        .filter { ';' in it }
        .map { NewCard(it.substringBefore(';').trim(), it.substringAfter(';').trim()) }
        .filter { it.question.isNotEmpty() && it.answer.isNotEmpty() }
        .filter { questions.add(ignoringCase(it.question)) }
        .toList()
}

/** Both conversions are needed for letters such as the two lowercase forms of the Greek sigma. */
private fun ignoringCase(question: String) = question.lowercase().uppercase()

fun importLabel(count: Int): String = "${cardCountLabel(count)} imported"
