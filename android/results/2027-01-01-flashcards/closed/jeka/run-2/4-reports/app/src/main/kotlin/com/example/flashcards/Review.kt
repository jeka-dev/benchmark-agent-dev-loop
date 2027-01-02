package com.example.flashcards

/** A review in progress. Each change gives a new review. */
data class Review(
    /** The cards already seen, then those still to see. */
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    val againCount: Int = 0,
) {
    /** The card to show, or null when the review is finished. */
    val card: Card? get() = queue.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${queue.size}"

    /** Every card seen was either known, or marked again. */
    val knownCount: Int get() = index - againCount

    val summaryLabel: String get() = "Finished: $knownCount known, $againCount again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    /** Does nothing while the answer is hidden. */
    fun markKnown(): Review = if (answerShown) copy(index = index + 1, answerShown = false) else this

    /** Puts the card back after the others. Does nothing while the answer is hidden. */
    fun markAgain(): Review {
        val current = card
        if (current == null || !answerShown) return this
        return Review(queue + current, index + 1, answerShown = false, againCount = againCount + 1)
    }
}

/** Starts a review of the cards, or returns null if there is none. */
fun newReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
