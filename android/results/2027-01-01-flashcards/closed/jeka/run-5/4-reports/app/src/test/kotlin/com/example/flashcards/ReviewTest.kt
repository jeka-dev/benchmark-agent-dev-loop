package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val cards = listOf("A", "B", "C").mapIndexed { i, name ->
        Card(id = i + 1L, question = "Question $name", answer = "Answer $name")
    }
    private val review = newReviewOrNull(cards)!!

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun `there is no review without any card`() {
        assertNull(newReviewOrNull(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        assertEquals(cards[0], review.currentCard)
        assertEquals("1 / 3", review.positionText)
        assertFalse(review.isAnswerShown)
    }

    @Test
    fun `showing the answer stays on the same card`() {
        val shown = review.showAnswer()

        assertTrue(shown.isAnswerShown)
        assertEquals(cards[0], shown.currentCard)
        assertEquals("1 / 3", shown.positionText)
    }

    @Test
    fun `known goes to the next card, its answer hidden`() {
        val next = review.known()

        assertEquals(cards[1], next.currentCard)
        assertEquals("2 / 3", next.positionText)
        assertFalse(next.isAnswerShown)
    }

    @Test
    fun `again goes to the next card, its answer hidden, and the total grows`() {
        val next = review.again()

        assertEquals(cards[1], next.currentCard)
        assertEquals("2 / 4", next.positionText)
        assertFalse(next.isAnswerShown)
    }

    @Test
    fun `a card cannot be marked while its answer is hidden`() {
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun `the review is finished when every card is known`() {
        val finished = review.known().known().known()

        assertNull(finished.currentCard)
        assertEquals("Finished: 3 known, 0 again", finished.resultText)
    }

    @Test
    fun `a card marked again comes back after the others`() {
        val last = review.again().known().known()

        assertEquals(cards[0], last.currentCard)
        assertEquals("4 / 4", last.positionText)
        assertEquals("Finished: 3 known, 1 again", last.known().resultText)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val last = review.again().known().known().again()

        assertEquals(cards[0], last.currentCard)
        assertEquals("5 / 5", last.positionText)
        val finished = last.known()
        assertNull(finished.currentCard)
        assertEquals("Finished: 3 known, 2 again", finished.resultText)
    }
}
