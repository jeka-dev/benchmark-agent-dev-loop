package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {
    private val peru = Card(1, "Capital of Peru?", "Lima")
    private val chile = Card(2, "Capital of Chile?", "Santiago")
    private val cuba = Card(3, "Capital of Cuba?", "Havana")
    private val review = newReview(listOf(peru, chile, cuba))!!

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun `there is no review without cards`() {
        assertNull(newReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        assertEquals(peru, review.card)
        assertEquals("1 / 3", review.position)
        assertFalse(review.answerShown)
        assertTrue(review.showAnswer().answerShown)
    }

    @Test
    fun `known and again both go to the next card, its answer hidden`() {
        for (next in listOf(review.known(), review.again())) {
            assertEquals(chile, next.card)
            assertFalse(next.answerShown)
        }
        assertEquals("2 / 3", review.known().position)
        assertEquals("2 / 4", review.again().position)
    }

    @Test
    fun `a card cannot be marked while its answer is hidden`() {
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val last = review.again().known().known()

        assertEquals(peru, last.card)
        assertEquals("4 / 4", last.position)
        assertNull(last.known().card)
        assertEquals("Finished: 3 known, 1 again", last.known().summary)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val last = newReview(listOf(peru))!!.again().again()

        assertEquals(peru, last.card)
        assertEquals("3 / 3", last.position)
        assertEquals("Finished: 1 known, 2 again", last.known().summary)
    }

    @Test
    fun `a review where every card is known has no card again`() {
        val finished = review.known().known().known()

        assertNull(finished.card)
        assertEquals("Finished: 3 known, 0 again", finished.summary)
    }
}
