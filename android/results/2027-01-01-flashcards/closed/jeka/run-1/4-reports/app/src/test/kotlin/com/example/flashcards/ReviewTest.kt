package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val one = Card("one", "1", id = 1)
    private val two = Card("two", "2", id = 2)
    private val three = Card("three", "3", id = 3)

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun `there is no review without cards`() {
        assertNull(startReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        val review = startReview(listOf(one, two, three))!!

        assertEquals(one, review.currentCard)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.isAnswerShown)
        assertTrue(review.showAnswer().isAnswerShown)
    }

    @Test
    fun `known and again both go to the next card, its answer hidden`() {
        val review = Review(listOf(one, two))

        for (next in listOf(review.known(), review.again())) {
            assertEquals(two, next.currentCard)
            assertFalse(next.isAnswerShown)
        }
    }

    @Test
    fun `a card can't be marked while its answer is hidden`() {
        val review = Review(listOf(one, two))

        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val second = Review(listOf(one, two, three)).again()
        assertEquals("2 / 4", second.positionLabel)

        val last = second.known().known()
        assertEquals(one, last.currentCard)
        assertEquals("4 / 4", last.positionLabel)

        assertEquals("Finished: 3 known, 1 again", last.known().summaryLabel)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val review = Review(listOf(one)).again().again()

        assertEquals(one, review.currentCard)
        assertEquals("3 / 3", review.positionLabel)
        assertNull(review.known().currentCard)
        assertEquals("Finished: 1 known, 2 again", review.known().summaryLabel)
    }
}
