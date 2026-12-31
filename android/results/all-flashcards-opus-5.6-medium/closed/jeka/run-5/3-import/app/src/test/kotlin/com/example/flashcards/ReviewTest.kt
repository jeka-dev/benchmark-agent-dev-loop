package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val italy = Card(1, "Capital of Italy?", "Rome")
    private val spain = Card(2, "Capital of Spain?", "Madrid")
    private val france = Card(3, "Capital of France?", "Paris")

    private val review = Review(listOf(italy, spain, france))

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    private fun assertCurrent(card: Card, position: Int, total: Int, review: Review) {
        assertEquals(card, review.card)
        assertEquals(position, review.position)
        assertEquals(total, review.total)
        assertFalse(review.answerShown)
    }

    private fun assertFinished(known: Int, again: Int, review: Review) {
        assertNull(review.card)
        assertEquals(known, review.knownCount)
        assertEquals(again, review.againCount)
    }

    @Test
    fun `there is no review without cards`() {
        assertNull(newReviewOrNull(emptyList()))
    }

    @Test
    fun `a review starts on the first card, with its answer hidden`() {
        assertCurrent(italy, 1, 3, newReviewOrNull(listOf(italy, spain, france))!!)
    }

    @Test
    fun `showing the answer stays on the same card`() {
        val shown = review.showAnswer()
        assertTrue(shown.answerShown)
        assertEquals(italy, shown.card)
        assertEquals(1, shown.position)
    }

    @Test
    fun `known goes to the next card, with its answer hidden`() {
        assertCurrent(spain, 2, 3, review.known())
    }

    @Test
    fun `a card cannot be marked while its answer is hidden`() {
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val afterAgain = review.again()
        assertCurrent(spain, 2, 4, afterAgain)
        val last = afterAgain.known().known()
        assertCurrent(italy, 4, 4, last)
        assertFinished(known = 3, again = 1, last.known())
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val single = Review(listOf(italy)).again()
        assertCurrent(italy, 2, 2, single)
        assertCurrent(italy, 3, 3, single.again())
        assertFinished(known = 1, again = 2, single.again().known())
    }

    @Test
    fun `cards marked again come back in the order they were marked`() {
        val seenOnce = review.again().known().again()
        assertCurrent(italy, 4, 5, seenOnce)
        assertCurrent(france, 5, 5, seenOnce.known())
    }

    @Test
    fun `a review where every card is known finishes without again`() {
        assertFinished(known = 3, again = 0, review.known().known().known())
    }

    @Test
    fun `the position and the result are shown as text`() {
        assertEquals("1 / 3", positionText(review))
        val last = review.again().known().known()
        assertEquals("4 / 4", positionText(last))
        assertEquals("Finished: 3 known, 1 again", finishedText(last.known()))
    }
}
