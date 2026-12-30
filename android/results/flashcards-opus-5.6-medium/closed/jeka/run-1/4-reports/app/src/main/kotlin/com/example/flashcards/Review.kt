package com.example.flashcards

/**
 * A review in progress. It refers to the cards by id, to stay small when Android saves the state of the screen.
 *
 * @param queue the ids of all the cards to show, those already seen included. A card marked "again" is added at the end.
 * @param index the index in [queue] of the current card, or the size of [queue] when the review is finished
 */
data class Review(
    val queue: List<Long>,
    val index: Int = 0,
    val answerShown: Boolean = false,
    val knownCount: Int = 0,
    val againCount: Int = 0,
) {
    /** The id of the card to show, or null when the review is finished. */
    val currentId: Long? get() = queue.getOrNull(index)

    val positionText: String get() = "${index + 1} / ${queue.size}"

    val summaryText: String get() = "Finished: $knownCount known, $againCount again"

    fun showAnswer(): Review = if (currentId == null) this else copy(answerShown = true)

    /** Does nothing while the answer is hidden, so that a double tap doesn't also mark the next card. */
    fun markKnown(): Review =
        if (!answerShown) this
        else copy(index = index + 1, answerShown = false, knownCount = knownCount + 1)

    /** Does nothing while the answer is hidden, as [markKnown]. */
    fun markAgain(): Review =
        if (!answerShown) this
        else copy(
            queue = queue + queue[index],
            index = index + 1,
            answerShown = false,
            againCount = againCount + 1,
        )

    /** Skips the remaining cards that no longer exist: one can be deleted just before the review starts. */
    fun withoutDeleted(existingIds: Set<Long>): Review {
        val remaining = queue.drop(index)
        val kept = remaining.filter { it in existingIds }
        return if (kept.size == remaining.size) this
        else copy(
            queue = queue.take(index) + kept,
            answerShown = answerShown && kept.firstOrNull() == currentId,
        )
    }
}

/** Starts the review of these cards, or returns null when there is none. */
fun startReview(cards: List<Card>): Review? =
    if (cards.isEmpty()) null else Review(queue = cards.map { it.id })
