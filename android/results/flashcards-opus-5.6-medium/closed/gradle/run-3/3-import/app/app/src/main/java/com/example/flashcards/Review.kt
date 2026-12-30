package com.example.flashcards

/** The rules of a review: goes through [queue], where a card marked again is put back at the end. */
data class Review(
    val queue: List<Card>,
    val index: Int = 0,
    val again: Int = 0,
    val isAnswerShown: Boolean = false,
) {
    /** The card to review, or null when the review is finished. */
    val current: Card?
        get() = queue.getOrNull(index)

    /** `1 / 3`, `2 / 3`... */
    val positionLabel: String
        get() = "${index + 1} / ${queue.size}"

    /** `Finished: 3 known, 1 again`. */
    val summary: String
        get() = "Finished: ${index - again} known, $again again"

    fun showAnswer(): Review = if (current == null) this else copy(isAnswerShown = true)

    /** Goes to the next card. Does nothing while the answer is hidden, as after a double press. */
    fun markKnown(): Review =
        if (isAnswerShown) copy(index = index + 1, isAnswerShown = false) else this

    /** Same as [markKnown], but the card comes back after the others. */
    fun markAgain(): Review {
        val card = current
        if (!isAnswerShown || card == null) return this
        return Review(queue + card, index + 1, again + 1)
    }
}
