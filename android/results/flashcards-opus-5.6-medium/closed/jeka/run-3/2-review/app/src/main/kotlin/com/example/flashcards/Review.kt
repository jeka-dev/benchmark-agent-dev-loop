package com.example.flashcards

/**
 * A review in progress. Each change returns a new review.
 *
 * @property queue the ids of the cards to show, in order, including those already shown.
 * A card marked "Again" is added at the end, once per time it is marked.
 * @property index the place of the current card in the queue, or the size of the queue when no card is left
 */
data class Review(
    val queue: List<Long>,
    val index: Int = 0,
    val answerShown: Boolean = false,
    val againCount: Int = 0,
) {
    val isFinished: Boolean get() = index >= queue.size

    /** The id of the card to show, or null when the review is finished. */
    val currentCardId: Long? get() = queue.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${queue.size}"

    /** Each "Again" added one entry to the queue: the others are the distinct cards, all known in the end. */
    val finishedLabel: String get() = "Finished: ${queue.size - againCount} known, $againCount again"

    fun showAnswer(): Review = copy(answerShown = true)

    fun known(): Review = copy(index = index + 1, answerShown = false)

    fun again(): Review = copy(
        queue = queue + queue[index],
        index = index + 1,
        answerShown = false,
        againCount = againCount + 1,
    )
}

/** Starts a review of these cards, or returns null when there is none. */
fun startReview(cards: List<Card>): Review? =
    if (cards.isEmpty()) null else Review(queue = cards.map { it.id })
