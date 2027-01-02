package com.example.flashcards

/**
 * A review of cards. [cards] holds all those to show, in order: a card marked "again" is appended to it.
 * The functions that do not apply to the current state return it unchanged.
 */
data class Review(
    private val cards: List<Flashcard>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    val knownCount: Int = 0,
    val againCount: Int = 0,
) {
    /** `null` when the review is finished. */
    val card: Flashcard? get() = cards.getOrNull(index)

    val positionText: String get() = "${index + 1} / ${cards.size}"

    val summaryText: String get() = "Finished: $knownCount known, $againCount again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    fun markKnown(): Review =
        if (!answerShown) this
        else copy(index = index + 1, answerShown = false, knownCount = knownCount + 1)

    fun markAgain(): Review {
        val current = card
        return if (!answerShown || current == null) this
        else copy(
            cards = cards + current,
            index = index + 1,
            answerShown = false,
            againCount = againCount + 1,
        )
    }
}

/** Returns `null` if there is no card to review. */
fun reviewOf(cards: List<Flashcard>): Review? = if (cards.isEmpty()) null else Review(cards)
