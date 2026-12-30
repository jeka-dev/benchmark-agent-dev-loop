package com.example.flashcards

/** A review in progress. Each action returns the next state, free of any Android dependency. */
@ConsistentCopyVisibility
data class Review private constructor(
    /** The cards to show, those marked "again" being appended once per time they are marked. */
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    private val againCount: Int = 0,
) {
    /** The card to show, or null when the review is finished. */
    val card: Card? get() = queue.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${queue.size}"

    /** Each card seen was either known or marked "again". */
    val summaryLabel: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    /** Does nothing while the answer is hidden, so that a double tap doesn't skip a card. */
    fun known(): Review = if (answerShown) copy(index = index + 1, answerShown = false) else this

    /** Does nothing while the answer is hidden, like [known]. */
    fun again(): Review {
        val current = card
        if (!answerShown || current == null) return this
        return Review(queue + current, index + 1, againCount = againCount + 1)
    }

    companion object {
        /** Returns null when there is no card to review. */
        fun start(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
    }
}
