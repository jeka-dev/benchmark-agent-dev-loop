package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val one = Card("One", "uno", id = 1)
    private val two = Card("Two", "dos", id = 2)
    private val three = Card("Three", "tres", id = 3)
    private val review = newReview(listOf(one, two, three))!!

    private fun Review.answerKnown() = showAnswer().known()
    private fun Review.answerAgain() = showAnswer().again()

    @Test
    fun `there is no review without cards`() {
        assertNull(newReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        assertEquals(one, review.card)
        assertEquals("1 / 3", review.positionText)
        assertFalse(review.answerShown)
        assertTrue(review.showAnswer().answerShown)
    }

    @Test
    fun `known and again go to the next card, its answer hidden`() {
        for (next in listOf(review.answerKnown(), review.answerAgain())) {
            assertEquals(two, next.card)
            assertFalse(next.answerShown)
        }
        assertEquals("2 / 3", review.answerKnown().positionText)
        assertEquals("2 / 4", review.answerAgain().positionText)
    }

    @Test
    fun `known and again are ignored while the answer is hidden`() {
        assertEquals(review, review.known())
        assertEquals(review, review.again())
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val last = review.answerAgain().answerKnown().answerKnown()

        assertEquals(one, last.card)
        assertEquals("4 / 4", last.positionText)
        assertEquals("Finished: 3 known, 1 again", last.answerKnown().resultText)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val twice = newReview(listOf(one))!!.answerAgain().answerAgain()

        assertEquals(one, twice.card)
        assertEquals("3 / 3", twice.positionText)
        val finished = twice.answerKnown()
        assertNull(finished.card)
        assertEquals("Finished: 1 known, 2 again", finished.resultText)
    }

    @Test
    fun `a review is finished when every card is known`() {
        val last = review.answerKnown().answerKnown()
        assertNotNull(last.card)

        val finished = last.answerKnown()
        assertNull(finished.card)
        assertEquals("Finished: 3 known, 0 again", finished.resultText)
    }
}
