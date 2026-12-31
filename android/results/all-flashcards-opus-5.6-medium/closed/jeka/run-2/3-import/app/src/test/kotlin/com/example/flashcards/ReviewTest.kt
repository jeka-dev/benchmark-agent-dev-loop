package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val threeCards = startReview(listOf(card(10), card(20), card(30)))!!

    @Test
    fun `there is no review without cards`() {
        assertNull(startReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        assertEquals(10L, threeCards.currentCardId)
        assertEquals("1 / 3", threeCards.positionLabel)
        assertFalse(threeCards.answerShown)
    }

    @Test
    fun `showing the answer stays on the same card`() {
        val review = threeCards.showAnswer()

        assertTrue(review.answerShown)
        assertEquals(10L, review.currentCardId)
        assertEquals("1 / 3", review.positionLabel)
    }

    @Test
    fun `a known card gives way to the next one, its answer hidden`() {
        val review = threeCards.known()

        assertEquals(20L, review.currentCardId)
        assertEquals("2 / 3", review.positionLabel)
        assertFalse(review.answerShown)
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val second = threeCards.again()
        assertEquals(20L, second.currentCardId)
        assertEquals("2 / 4", second.positionLabel)
        assertFalse(second.answerShown)

        val last = second.known().known()
        assertEquals(10L, last.currentCardId)
        assertEquals("4 / 4", last.positionLabel)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val review = startReview(listOf(card(10)))!!.again().again()
        assertEquals(10L, review.currentCardId)
        assertEquals("3 / 3", review.positionLabel)

        val finished = review.known()
        assertNull(finished.currentCardId)
        assertEquals("Finished: 1 known, 2 again", finished.summary)
    }

    @Test
    fun `the summary counts the cards known in the end and the times again was pressed`() {
        assertEquals("Finished: 3 known, 0 again", threeCards.known().known().known().summary)
        assertEquals("Finished: 3 known, 1 again", threeCards.known().again().known().known().summary)
    }

    @Test
    fun `a card cannot be marked while its answer is hidden`() {
        assertEquals(threeCards, threeCards.markKnown())
        assertEquals(threeCards, threeCards.markAgain())
    }

    private fun card(id: Long) = Card(id, "question $id", "answer $id")

    private fun Review.known() = showAnswer().markKnown()

    private fun Review.again() = showAnswer().markAgain()
}
