package com.example.flashcards

/** A review in progress. A card marked "again" is added at the end of [cards], so it can be there several times. */
data class Review(
    private val cards: List<Card>,
    private val index: Int = 0,
    val isAnswerShown: Boolean = false,
    val knownCount: Int = 0,
    val againCount: Int = 0,
) {

    /** The card to review, or `null` when the review is finished. */
    val currentCard: Card? get() = cards.getOrNull(index)

    val positionText: String get() = "${index + 1} / ${cards.size}"

    val resultText: String get() = "Finished: $knownCount known, $againCount again"

    fun showAnswer(): Review = if (currentCard == null) this else copy(isAnswerShown = true)

    /** Does nothing while the answer is hidden, so that a double tap does not skip the next card. */
    fun markKnown(): Review {
        if (!isAnswerShown) return this
        return copy(index = index + 1, isAnswerShown = false, knownCount = knownCount + 1)
    }

    /** Same as [markKnown], but the card comes back after the others. */
    fun markAgain(): Review {
        val card = currentCard
        if (!isAnswerShown || card == null) return this
        return copy(
            cards = cards + card,
            index = index + 1,
            isAnswerShown = false,
            againCount = againCount + 1,
        )
    }
}

/** Returns the review of these cards, or `null` when there is no card. */
fun newReviewOrNull(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
