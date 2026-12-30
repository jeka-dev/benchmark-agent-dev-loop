package com.example.flashcards

/**
 * A review in progress. [cards] are the cards to show, in order: a card marked "again" is added at the end,
 * so it can be there several times. [index] is the one to show now.
 */
data class Review(
    val cards: List<Card>,
    val index: Int = 0,
    val answerShown: Boolean = false,
    val knownCount: Int = 0,
    val againCount: Int = 0,
) {
    /** The card to show, or null when the review is finished. */
    val currentCard: Card? get() = cards.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${cards.size}"

    val summary: String get() = "Finished: $knownCount known, $againCount again"

    fun showAnswer(): Review = if (currentCard == null) this else copy(answerShown = true)

    /** Like [again], does nothing while the answer is hidden, so a double tap does not skip the next card. */
    fun known(): Review {
        if (!answerShown) return this
        return copy(index = index + 1, answerShown = false, knownCount = knownCount + 1)
    }

    fun again(): Review {
        val card = currentCard
        if (!answerShown || card == null) return this
        return copy(cards = cards + card, index = index + 1, answerShown = false, againCount = againCount + 1)
    }
}

/** Starts a review of the cards, or returns null when there is none. */
fun startReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
