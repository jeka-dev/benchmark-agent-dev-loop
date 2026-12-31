package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val rome = Card(1, "Capital of Italy?", "Rome")
    private val madrid = Card(2, "Capital of Spain?", "Madrid")
    private val paris = Card(3, "Capital of France?", "Paris")

    private val review = startReview(listOf(rome, madrid, paris))!!

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun `there is no review without cards`() {
        assertNull(startReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        assertEquals(rome, review.currentCard)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.answerShown)
        assertTrue(review.showAnswer().answerShown)
    }

    @Test
    fun `known and again both go to the next card, its answer hidden`() {
        for (next in listOf(review.known(), review.again())) {
            assertEquals(madrid, next.currentCard)
            assertFalse(next.answerShown)
        }
        assertEquals("2 / 3", review.known().positionLabel)
        assertEquals("2 / 4", review.again().positionLabel)
    }

    @Test
    fun `a card cannot be marked while its answer is hidden`() {
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun `a review where every card is known`() {
        val finished = review.known().known().known()

        assertNull(finished.currentCard)
        assertEquals("Finished: 3 known, 0 again", finished.summary)
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val last = review.again().known().known()

        assertEquals(rome, last.currentCard)
        assertEquals("4 / 4", last.positionLabel)
        assertEquals("Finished: 3 known, 1 again", last.known().summary)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val last = review.again().known().known().again()

        assertEquals(rome, last.currentCard)
        assertEquals("5 / 5", last.positionLabel)
        assertEquals("Finished: 3 known, 2 again", last.known().summary)
    }
}
