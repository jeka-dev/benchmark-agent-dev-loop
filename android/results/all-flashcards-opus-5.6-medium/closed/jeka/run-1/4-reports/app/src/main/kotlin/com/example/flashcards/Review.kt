package com.example.flashcards

/**
 * A review of the cards, one after the other.
 *
 * @property cards the cards to go through: those marked "again" are added at the end, once per time they are marked
 * @property index the current card in [cards], or the size of [cards] when the review is finished
 */
data class Review(
    val cards: List<Card>,
    val index: Int = 0,
    val answerShown: Boolean = false,
    val againCount: Int = 0,
) {
    /** `null` when the review is finished. */
    val currentCard: Card? get() = cards.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${cards.size}"

    /** Each card already passed was marked either "known" or "again". */
    val summary: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (currentCard == null) this else copy(answerShown = true)

    // While the answer is hidden, the next two do nothing: a double tap must not mark a card that was not seen.

    fun markKnown(): Review =
        if (!answerShown) this else copy(index = index + 1, answerShown = false)

    fun markAgain(): Review {
        val card = currentCard
        return if (!answerShown || card == null) this
        else copy(cards = cards + card, index = index + 1, answerShown = false, againCount = againCount + 1)
    }
}

/** Returns `null` if there is no card to review. */
fun startReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
