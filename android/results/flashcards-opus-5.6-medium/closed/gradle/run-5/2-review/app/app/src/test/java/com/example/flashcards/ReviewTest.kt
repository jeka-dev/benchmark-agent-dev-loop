package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val a = Card(1, "a", "1")
    private val b = Card(2, "b", "2")
    private val c = Card(3, "c", "3")

    private fun start(vararg cards: Card) = Review.start(cards.toList())!!
    private fun Review.markKnown() = showAnswer().known()
    private fun Review.markAgain() = showAnswer().again()

    @Test
    fun `does not start without any card`() {
        assertNull(Review.start(emptyList()))
    }

    @Test
    fun `starts on the first card, its answer hidden`() {
        val review = start(a, b, c)

        assertEquals(a, review.card)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.answerShown)
    }

    @Test
    fun `shows the answer of the same card`() {
        val review = start(a, b).showAnswer()

        assertTrue(review.answerShown)
        assertEquals(a, review.card)
        assertEquals("1 / 2", review.positionLabel)
    }

    @Test
    fun `goes to the next card, its answer hidden`() {
        for (review in listOf(start(a, b).markKnown(), start(a, b).markAgain())) {
            assertEquals(b, review.card)
            assertFalse(review.answerShown)
        }
    }

    @Test
    fun `cannot mark a card while its answer is hidden`() {
        val review = start(a, b)

        assertEquals(review, review.known())
        assertEquals(review, review.again())
    }

    @Test
    fun `finishes when every card is known`() {
        val review = start(a, b, c).markKnown().markKnown().markKnown()

        assertNull(review.card)
        assertEquals("Finished: 3 known, 0 again", review.summaryLabel)
    }

    @Test
    fun `brings a card marked again back after the others`() {
        val review = start(a, b, c).markAgain()
        assertEquals("2 / 4", review.positionLabel)

        val last = review.markKnown().markKnown()
        assertEquals(a, last.card)
        assertEquals("4 / 4", last.positionLabel)
        assertEquals("Finished: 3 known, 1 again", last.markKnown().summaryLabel)
    }

    @Test
    fun `brings a card back once per time it is marked again`() {
        val second = start(a).markAgain()
        assertEquals(a, second.card)
        assertEquals("2 / 2", second.positionLabel)

        val third = second.markAgain()
        assertEquals(a, third.card)
        assertEquals("3 / 3", third.positionLabel)

        val finished = third.markKnown()
        assertNull(finished.card)
        assertEquals("Finished: 1 known, 2 again", finished.summaryLabel)
    }
}
