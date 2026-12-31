package com.example.flashcards

/**
 * A review in progress. A card marked "again" is added at the end of [queue], so the cards known in the end are those
 * that are in the queue without being marked.
 */
data class Review(
    private val queue: List<Card>,
    private val index: Int = 0,
    val isAnswerShown: Boolean = false,
    private val againCount: Int = 0,
) {

    /** The card to review, or null when the review is finished. */
    val currentCard: Card? get() = queue.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${queue.size}"

    val summaryLabel: String get() = "Finished: ${queue.size - againCount} known, $againCount again"

    fun showAnswer(): Review = if (currentCard == null) this else copy(isAnswerShown = true)

    /** Like [markAgain], has no effect while the answer is hidden: a double tap must not skip the next card. */
    fun markKnown(): Review = if (isAnswerShown) copy(index = index + 1, isAnswerShown = false) else this

    fun markAgain(): Review {
        val card = currentCard
        return if (card == null || !isAnswerShown) this
        else copy(queue = queue + card, againCount = againCount + 1).markKnown()
    }
}

/** Returns the review of these cards, or null when there is none. */
fun newReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
