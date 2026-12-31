package com.example.flashcards

import java.io.Serializable

/**
 * The progress of a review. It holds the ids of the cards rather than the cards, to stay small enough to be saved with
 * the state of the screen, however many cards there are.
 *
 * @param cardIds the cards to show, in order. A card is there once more each time it is marked "again".
 * @param index the current one in [cardIds], or its size when the review is finished
 */
data class Review(
    private val cardIds: List<Long>,
    private val index: Int = 0,
    val answerShown: Boolean = false,
    private val againCount: Int = 0,
) : Serializable {

    /** Null when no card is left. */
    val currentCardId: Long? get() = cardIds.getOrNull(index)

    val positionLabel: String get() = "${index + 1} / ${cardIds.size}"

    /** Every pass on a card ends with either "known" or "again". */
    val summary: String get() = "Finished: ${index - againCount} known, $againCount again"

    fun showAnswer(): Review = if (currentCardId == null) this else copy(answerShown = true)

    /** Does nothing while the answer is hidden, so that a double tap does not mark the next card too. */
    fun markKnown(): Review = if (answerShown) copy(index = index + 1, answerShown = false) else this

    /** Same as [markKnown] while the answer is hidden. */
    fun markAgain(): Review {
        val id = currentCardId
        if (!answerShown || id == null) return this
        return copy(cardIds = cardIds + id, index = index + 1, answerShown = false, againCount = againCount + 1)
    }
}

/** Returns null when there is no card to review. */
fun startReview(cards: List<Card>): Review? = if (cards.isEmpty()) null else Review(cards.map { it.id })
