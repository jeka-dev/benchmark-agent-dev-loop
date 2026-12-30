package com.example.flashcards

import java.util.TreeSet

/**
 * Returns the cards to add from a text shared by another application, in its order.
 *
 * Each line is a question and an answer separated by the first `;`. The lines which are
 * not a card are ignored, and so are those whose question is, whatever the case, in
 * [existingQuestions] or in a card earlier in the text.
 */
fun cardsToImport(text: String, existingQuestions: List<String>): List<CardDraft> {
    val knownQuestions = TreeSet(String.CASE_INSENSITIVE_ORDER).apply { addAll(existingQuestions) }
    return text.lineSequence()
        .filter { ';' in it }
        .mapNotNull { line -> cardDraftOf(line.substringBefore(';'), line.substringAfter(';')) }
        .filter { knownQuestions.add(it.question) }
        .toList()
}

/** The number of cards just imported, as shown on the screen. */
fun importCountText(count: Int): String = "${cardCountText(count)} imported"
