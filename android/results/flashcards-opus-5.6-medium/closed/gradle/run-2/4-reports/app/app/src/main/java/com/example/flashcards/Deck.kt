package com.example.flashcards

data class Card(val id: Long, val question: String, val answer: String)

/** The cards, in the order they were added, and the rules to change them. */
data class Deck(val cards: List<Card> = emptyList()) {

    private val nextId: Long
        get() = (cards.maxOfOrNull { it.id } ?: 0) + 1

    /** Adds a card at the end, or returns this same deck when a text is blank. */
    fun add(question: String, answer: String): Deck {
        if (question.isBlank() || answer.isBlank()) return this
        return Deck(cards + Card(nextId, question.trim(), answer.trim()))
    }

    fun delete(id: Long): Deck = Deck(cards.filterNot { it.id == id })

    /**
     * Adds at the end a card for each line of [text] like `question;answer`. Ignores the other
     * lines, and those whose question is already in the deck, whatever the case.
     */
    fun import(text: String): Deck {
        val knownQuestions = cards.mapTo(HashSet()) { it.question.ignoringCase() }
        var id = nextId
        val imported = text.lines().mapNotNull { line ->
            // Without a separator, the answer is blank.
            val question = line.substringBefore(';').trim()
            val answer = line.substringAfter(';', missingDelimiterValue = "").trim()
            when {
                question.isEmpty() || answer.isEmpty() -> null
                !knownQuestions.add(question.ignoringCase()) -> null
                else -> Card(id++, question, answer)
            }
        }
        return Deck(cards + imported)
    }
}

/** A number of cards, in words. */
fun cardCountLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"

fun importLabel(count: Int): String = "${cardCountLabel(count)} imported"

// Both conversions are needed: some letters, as the Greek sigma, have two lower cases.
private fun String.ignoringCase() = lowercase().uppercase()
