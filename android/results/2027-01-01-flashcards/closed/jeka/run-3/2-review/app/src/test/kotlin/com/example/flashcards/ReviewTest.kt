package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val a = Card(id = 1, question = "A?", answer = "a")
    private val b = Card(id = 2, question = "B?", answer = "b")
    private val c = Card(id = 3, question = "C?", answer = "c")

    private fun review(vararg cards: Card): Review = newReview(cards.toList())!!
    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun `there is no review without card`() {
        assertNull(newReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        val review = review(a, b, c)

        assertEquals(a, review.current)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.answerShown)
        assertTrue(review.showAnswer().answerShown)
    }

    @Test
    fun `known and again both go to the next card, its answer hidden`() {
        for (next in listOf(review(a, b).known(), review(a, b).again())) {
            assertEquals(b, next.current)
            assertFalse(next.answerShown)
        }
    }

    @Test
    fun `a card cannot be marked while its answer is hidden`() {
        val review = review(a, b)

        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun `a card marked again comes back after the others, and the total grows`() {
        val review = review(a, b, c).again()
        assertEquals("2 / 4", review.positionLabel)

        val last = review.known().known()
        assertEquals(a, last.current)
        assertEquals("4 / 4", last.positionLabel)

        val finished = last.known()
        assertNull(finished.current)
        assertEquals("Finished: 3 known, 1 again", finished.summary)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        val review = review(a).again().again()
        assertEquals(a, review.current)
        assertEquals("3 / 3", review.positionLabel)

        val finished = review.known()
        assertNull(finished.current)
        assertEquals("Finished: 1 known, 2 again", finished.summary)
    }

    @Test
    fun `every card known finishes the review`() {
        val finished = review(a, b).known().known()

        assertNull(finished.current)
        assertEquals("Finished: 2 known, 0 again", finished.summary)
    }
}
