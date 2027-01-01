package com.example.flashcards

/**
 * A review in progress, or finished when there is no [currentCard] left.
 *
 * @param cards the cards to show, in order, including those that come back
 * @param index the number of cards already done
 * @param againCount how many times a card was marked "Again"
 */
data class Review(
    val cards: List<Card>,
    val index: Int = 0,
    val againCount: Int = 0,
    val isAnswerShown: Boolean = false,
) {
    val currentCard: Card? get() = cards.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${cards.size}"

    /** Each card done was marked either "Known" or "Again". */
    val summaryLabel: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (currentCard == null) this else copy(isAnswerShown = true)

    /** Does nothing while the answer is hidden, so that a double tap doesn't skip the next card. */
    fun markKnown(): Review =
        if (!isAnswerShown) this else copy(index = index + 1, isAnswerShown = false)

    /** Like [markKnown], but the card comes back after the others. */
    fun markAgain(): Review {
        val card = currentCard
        return if (!isAnswerShown || card == null) this
        else markKnown().copy(cards = cards + card, againCount = againCount + 1)
    }
}

/** The review of these cards, or null if there is none. */
fun startReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards)
