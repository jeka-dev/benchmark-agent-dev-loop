package com.example.flashcards

/**
 * The review of some cards, one after the other. A card marked again comes back at the end of the queue.
 *
 * @param queue the cards to show, including those already seen
 * @param index the position in the queue of the current card
 * @param againCount how many times a card was marked again
 */
data class Review(
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    val againCount: Int = 0,
) {
    /** The card to show, or null when the review is finished. */
    val card: Card? get() = queue.getOrNull(index)

    val position: Int get() = index + 1

    val total: Int get() = queue.size

    /** Each card seen was marked either known or again. */
    val knownCount: Int get() = index - againCount

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    /** Does nothing until the answer is shown, so that a double tap doesn't skip the next card. */
    fun markKnown(): Review = if (answerShown) copy(index = index + 1, answerShown = false) else this

    /** Does nothing until the answer is shown, as [markKnown]. */
    fun markAgain(): Review {
        val current = card
        if (current == null || !answerShown) return this
        return Review(queue + current, index + 1, answerShown = false, againCount + 1)
    }
}

/** Returns the review of these cards, or null when there is none. */
fun newReviewOrNull(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)

fun positionText(review: Review): String = "${review.position} / ${review.total}"

fun finishedText(review: Review): String =
    "Finished: ${review.knownCount} known, ${review.againCount} again"
