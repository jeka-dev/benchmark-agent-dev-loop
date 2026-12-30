package com.example.flashcards

/** A review in progress. [queue] holds the cards already seen, then the ones to come. */
data class Review(
    private val queue: List<Card>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    val knownCount: Int = 0,
    val againCount: Int = 0,
) {
    /** The card to review, or null when the review is finished. */
    val card: Card? get() = queue.getOrNull(index)

    val positionText: String get() = "${index + 1} / ${queue.size}"

    val resultText: String get() = "Finished: $knownCount known, $againCount again"

    fun showAnswer(): Review = if (card == null) this else copy(answerShown = true)

    fun known(): Review = answered { copy(knownCount = knownCount + 1) }

    /** The card comes back after the others. */
    fun again(): Review = answered { card -> copy(queue = queue + card, againCount = againCount + 1) }

    // Ignored while the answer is hidden, so that a double tap doesn't also answer the next card.
    private fun answered(change: Review.(Card) -> Review): Review {
        val current = card
        return if (current == null || !answerShown) this
        else change(current).copy(index = index + 1, answerShown = false)
    }
}

/** The review of these cards, or null when there is none. */
fun newReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
