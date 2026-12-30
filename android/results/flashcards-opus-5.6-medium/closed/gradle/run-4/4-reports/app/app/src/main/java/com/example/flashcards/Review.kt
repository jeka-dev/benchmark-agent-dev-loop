package com.example.flashcards

/**
 * A review in progress. [queue] holds the cards already answered, then the current one,
 * at [index], then those to come. A card marked "again" is added once more at its end.
 */
data class Review(
    private val queue: List<Flashcard>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    val againCount: Int = 0,
) {
    /** The card to answer, or null when the review is finished. */
    val card: Flashcard? get() = queue.getOrNull(index)

    /** The position of the current card, as shown on the screen. */
    val positionText: String get() = "${index + 1} / ${queue.size}"

    /** The result, as shown on the screen once the review is finished. */
    val summaryText: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    // The two answers are ignored while the answer is hidden, so that a double tap
    // does not also mark the next card.

    fun markKnown(): Review =
        if (answerShown) copy(index = index + 1, answerShown = false) else this

    fun markAgain(): Review {
        val current = card
        if (current == null || !answerShown) return this
        return Review(queue + current, index + 1, answerShown = false, againCount = againCount + 1)
    }
}

/** Starts a review of the cards, or returns null when there is none. */
fun reviewOf(cards: List<Flashcard>): Review? = if (cards.isEmpty()) null else Review(cards)
