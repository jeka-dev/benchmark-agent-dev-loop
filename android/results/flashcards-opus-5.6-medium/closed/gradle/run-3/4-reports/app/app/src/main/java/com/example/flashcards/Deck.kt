package com.example.flashcards

data class Card(val id: Long, val question: String, val answer: String)

/** The rules of the application: an immutable list of cards, in the order they were added. */
data class Deck(val cards: List<Card> = emptyList()) {

    /** `0 cards`, `1 card`, `2 cards`... */
    val countLabel: String
        get() = countLabel(cards.size)

    /** Adds a card, trimmed, at the end. The deck is unchanged when one of the texts is blank. */
    fun add(question: String, answer: String): Deck {
        if (!isValid(question, answer)) return this
        return Deck(cards + Card(nextId(), question.trim(), answer.trim()))
    }

    /**
     * Adds a card for each line `question;answer` of the text. Ignores the other lines, and those
     * whose question is already in the deck or earlier in the text, whatever the case.
     */
    fun import(text: String): Deck {
        val questions = cards.mapTo(mutableSetOf()) { ignoringCase(it.question) }
        var id = nextId()
        val imported = buildList {
            for (line in text.lineSequence()) {
                if (';' !in line) continue
                val question = line.substringBefore(';').trim()
                val answer = line.substringAfter(';').trim()
                if (isValid(question, answer) && questions.add(ignoringCase(question))) {
                    add(Card(id++, question, answer))
                }
            }
        }
        return Deck(cards + imported)
    }

    fun delete(id: Long): Deck = Deck(cards.filterNot { it.id == id })

    /** A review of all the cards, or null when there is none. */
    fun startReview(): Review? = if (cards.isEmpty()) null else Review(cards)

    private fun nextId(): Long = (cards.maxOfOrNull { it.id } ?: 0) + 1

    companion object {
        fun isValid(question: String, answer: String): Boolean =
            question.isNotBlank() && answer.isNotBlank()

        /** `0 cards imported`, `1 card imported`, `2 cards imported`... */
        fun importedLabel(count: Int): String = "${countLabel(count)} imported"

        private fun countLabel(count: Int): String = if (count == 1) "1 card" else "$count cards"

        // Both conversions are needed for the letters with several lower case forms, as in Greek.
        private fun ignoringCase(text: String): String = text.lowercase().uppercase()
    }
}
