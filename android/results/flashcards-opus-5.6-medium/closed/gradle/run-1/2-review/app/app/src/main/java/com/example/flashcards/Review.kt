package com.example.flashcards

/**
 * A review in progress. [queue] holds the cards already seen, then the ones left: a card marked
 * "again" is added at its end, so it can be there several times.
 */
data class Review(
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    val known: Int = 0,
    val again: Int = 0,
) {
    /** The card to show, or null when the review is finished. */
    val card: Card? get() = queue.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${queue.size}"

    val summary: String get() = "Finished: $known known, $again again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    /** Like [markAgain], does nothing while the answer is hidden. */
    fun markKnown(): Review =
        if (answerShown) copy(index = index + 1, answerShown = false, known = known + 1) else this

    fun markAgain(): Review =
        if (answerShown) {
            copy(
                queue = queue + queue[index],
                index = index + 1,
                answerShown = false,
                again = again + 1,
            )
        } else {
            this
        }
}
