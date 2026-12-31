package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val italy = Card("Italy", "Rome", id = 1)
    private val spain = Card("Spain", "Madrid", id = 2)
    private val france = Card("France", "Paris", id = 3)

    private fun review(vararg cards: Card) = newReview(cards.toList())!!

    private fun Review.answerKnown() = showAnswer().known()

    private fun Review.answerAgain() = showAnswer().again()

    @Test
    fun `there is no review without cards`() {
        assertNull(newReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        val review = review(italy, spain, france)

        assertEquals(italy, review.card)
        assertEquals("1 / 3", review.positionText)
        assertFalse(review.answerShown)
        assertTrue(review.showAnswer().answerShown)
    }

    @Test
    fun `known and again both go to the next card, its answer hidden`() {
        val start = review(italy, spain)

        for (next in listOf(start.answerKnown(), start.answerAgain())) {
            assertEquals(spain, next.card)
            assertFalse(next.answerShown)
        }
    }

    @Test
    fun `a card cannot be marked while its answer is hidden`() {
        val review = review(italy, spain)

        assertEquals(review, review.known())
        assertEquals(review, review.again())
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val review = review(italy, spain, france).answerAgain()
        assertEquals("2 / 4", review.positionText)

        val last = review.answerKnown().answerKnown()

        assertEquals(italy, last.card)
        assertEquals("4 / 4", last.positionText)
        assertEquals("Finished: 3 known, 1 again", last.answerKnown().summaryText)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val review = review(italy).answerAgain().answerAgain()
        assertEquals(italy, review.card)
        assertEquals("3 / 3", review.positionText)

        val finished = review.answerKnown()

        assertNull(finished.card)
        assertEquals("Finished: 1 known, 2 again", finished.summaryText)
    }

    @Test
    fun `a review where every card is known finishes without again`() {
        val finished = review(italy, spain).answerKnown().answerKnown()

        assertNull(finished.card)
        assertEquals("Finished: 2 known, 0 again", finished.summaryText)
    }
}
