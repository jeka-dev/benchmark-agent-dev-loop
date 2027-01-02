package com.example.flashcards

/**
 * A review in progress.
 *
 * @param queue the cards already reviewed, the current one, then those to come. A card is there once more each time it is
 * marked "again".
 * @param index the index of the current card in [queue], or its size when the review is finished
 */
data class Review(
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    private val againCount: Int = 0,
) {
    /** The card to review, or null when the review is finished. */
    val current: Card? get() = queue.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${queue.size}"

    /** Each card reviewed is either known, or marked "again". */
    val summary: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (current == null) this else copy(answerShown = true)

    /** Does nothing while the answer is hidden, so that a double tap does not mark the next card too. */
    fun markKnown(): Review = if (answerShown) copy(index = index + 1, answerShown = false) else this

    /** Same as [markKnown], but the card comes back after the others. */
    fun markAgain(): Review {
        val card = current
        return if (answerShown && card != null) {
            copy(queue = queue + card, index = index + 1, answerShown = false, againCount = againCount + 1)
        } else {
            this
        }
    }
}

/** Returns the review of these cards, or null if there is none. */
fun newReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
