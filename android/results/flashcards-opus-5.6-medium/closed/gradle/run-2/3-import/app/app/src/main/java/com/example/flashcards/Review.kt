package com.example.flashcards

/**
 * A review of the cards, and the rules to go through it.
 *
 * [queue] holds the cards already seen, then the current one at [index], then those to come.
 */
data class Review(
    val queue: List<Card>,
    val index: Int = 0,
    val againCount: Int = 0,
    val answerShown: Boolean = false,
) {
    /** The card to answer, or null when the review is finished. */
    val current: Card?
        get() = queue.getOrNull(index)

    val positionLabel: String
        get() = "${index + 1} / ${queue.size}"

    // Each card seen was marked either known or again.
    val summary: String
        get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (current == null) this else copy(answerShown = true)

    /** Goes to the next card. Does nothing while the answer is hidden. */
    fun known(): Review =
        if (!answerShown) this else copy(index = index + 1, answerShown = false)

    /** Goes to the next card, and puts the current one back at the end. */
    fun again(): Review {
        val card = current
        if (card == null || !answerShown) return this
        return Review(queue + card, index + 1, againCount + 1)
    }

    companion object {
        /** Starts a review of [deck], or returns null when it has no card. */
        fun of(deck: Deck): Review? = if (deck.cards.isEmpty()) null else Review(deck.cards)
    }
}
