package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {
    private val italy = Card(1, "Italy?", "Rome")
    private val spain = Card(2, "Spain?", "Madrid")
    private val france = Card(3, "France?", "Paris")

    private fun review(vararg cards: Card): Review = startReview(cards.toList())!!

    @Test
    fun `there is no review without cards`() {
        assertNull(startReview(emptyList()))
    }

    @Test
    fun `a review starts with the first card, its answer hidden`() {
        val review = review(italy, spain, france)

        assertEquals(italy, review.currentCard)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.answerShown)
        assertTrue(review.showAnswer().answerShown)
    }

    @Test
    fun `known and again both go to the next card, its answer hidden`() {
        val shown = review(italy, spain).showAnswer()

        for (next in listOf(shown.known(), shown.again())) {
            assertEquals(spain, next.currentCard)
            assertFalse(next.answerShown)
        }
    }

    @Test
    fun `known and again do nothing while the answer is hidden`() {
        val review = review(italy, spain)

        assertEquals(review, review.known())
        assertEquals(review, review.again())
    }

    @Test
    fun `a card marked again comes back after the others and the total grows`() {
        var review = review(italy, spain, france).showAnswer().again()
        assertEquals("2 / 4", review.positionLabel)

        review = review.showAnswer().known().showAnswer().known()

        assertEquals(italy, review.currentCard)
        assertEquals("4 / 4", review.positionLabel)

        review = review.showAnswer().known()
        assertNull(review.currentCard)
        assertEquals("Finished: 3 known, 1 again", review.summary)
    }

    @Test
    fun `a card comes back once per time it is marked again`() {
        var review = review(italy).showAnswer().again().showAnswer().again()
        assertEquals(italy, review.currentCard)
        assertEquals("3 / 3", review.positionLabel)

        review = review.showAnswer().known()

        assertNull(review.currentCard)
        assertEquals("Finished: 1 known, 2 again", review.summary)
    }
}
