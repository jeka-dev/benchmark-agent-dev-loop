package com.example.flashcards

/**
 * A review in progress. The cards before [index] are done, and a card marked again is added at the end of [queue]:
 * it is there once more each time it is marked.
 */
data class Review(
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    private val againCount: Int = 0,
) {
    /** Null when the review is finished. */
    val card: Card? get() = queue.getOrNull(index)

    val position: String get() = "${index + 1} / ${queue.size}"

    /** Each card done was marked either known or again. */
    val summary: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    /** Does nothing while the answer is hidden, so that a double tap does not mark the next card too. */
    fun markKnown(): Review = if (answerShown) copy(index = index + 1, answerShown = false) else this

    /** Does nothing while the answer is hidden, as [markKnown]. */
    fun markAgain(): Review =
        if (answerShown) Review(queue + queue[index], index + 1, answerShown = false, againCount + 1) else this
}

/** The review of these cards, or null when there is none. */
fun newReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
