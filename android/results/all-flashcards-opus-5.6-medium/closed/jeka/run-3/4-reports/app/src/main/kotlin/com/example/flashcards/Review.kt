package com.example.flashcards

/** A review in progress. Each function returns the review that follows, or this one when it does not apply. */
data class Review(
    /** The cards to show, including those to show again. */
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    private val againCount: Int = 0,
) {
    /** `null` when no card is left. */
    val card: Card? get() = queue.getOrNull(index)

    val positionText: String get() = "${index + 1} / ${queue.size}"

    /** Every card passed was marked either known or again. */
    val summaryText: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    fun known(): Review = if (answerShown) copy(index = index + 1, answerShown = false) else this

    fun again(): Review {
        val current = card
        if (!answerShown || current == null) return this
        return Review(queue + current, index + 1, answerShown = false, againCount + 1)
    }
}

/** The review of these cards, or `null` when there is none. */
fun newReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
