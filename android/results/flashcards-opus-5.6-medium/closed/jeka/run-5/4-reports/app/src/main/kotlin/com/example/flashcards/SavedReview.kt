package com.example.flashcards

import android.os.Bundle

/** Holds the ids of the cards and not their texts, as Android limits the size of what is saved. */
fun Review.toBundle() = Bundle().apply {
    putLongArray("cardIds", cards.map { it.id }.toLongArray())
    putInt("index", index)
    putBoolean("answerShown", answerShown)
    putInt("knownCount", knownCount)
    putInt("againCount", againCount)
}

/** Returns null when a card of the review is not in [allCards] any more. */
fun Bundle.toReview(allCards: List<Card>): Review? {
    val cardsById = allCards.associateBy { it.id }
    val ids = getLongArray("cardIds") ?: return null
    return Review(
        cards = ids.map { cardsById[it] ?: return null },
        index = getInt("index"),
        answerShown = getBoolean("answerShown"),
        knownCount = getInt("knownCount"),
        againCount = getInt("againCount"),
    )
}
