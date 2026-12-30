package com.example.flashcards

/** A card which is not in the list yet. */
data class CardDraft(val question: String, val answer: String)

/**
 * The cards of a text with one `question;answer` per line. Leaves out the lines which are not a
 * card, and those whose question is in [knownQuestions] or earlier in the text, whatever the case.
 */
fun parseCards(text: String, knownQuestions: Iterable<String>): List<CardDraft> {
    val seen = knownQuestions.toSortedSet(String.CASE_INSENSITIVE_ORDER)
    return text.lineSequence()
        .filter { ';' in it }
        .map { CardDraft(it.substringBefore(';').trim(), it.substringAfter(';').trim()) }
        .filter { it.question.isNotEmpty() && it.answer.isNotEmpty() && seen.add(it.question) }
        .toList()
}

fun importedLabel(count: Int): String = "${cardCountLabel(count)} imported"
