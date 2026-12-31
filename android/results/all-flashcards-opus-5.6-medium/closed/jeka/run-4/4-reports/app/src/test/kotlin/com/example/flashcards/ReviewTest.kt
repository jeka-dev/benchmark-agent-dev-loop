package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val france = Card(1, "Capital of France?", "Paris")
    private val italy = Card(2, "Capital of Italy?", "Rome")
    private val spain = Card(3, "Capital of Spain?", "Madrid")

    private val review = newReview(listOf(france, italy, spain))!!

    @Test
    fun newReview_isNull_withoutCards() {
        assertNull(newReview(emptyList()))
    }

    @Test
    fun newReview_startsWithTheFirstCard_answerHidden() {
        assertEquals(france, review.currentCard)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.isAnswerShown)
    }

    @Test
    fun showAnswer_staysOnTheSameCard() {
        val shown = review.showAnswer()

        assertTrue(shown.isAnswerShown)
        assertEquals(france, shown.currentCard)
        assertEquals("1 / 3", shown.positionLabel)
    }

    @Test
    fun markKnown_goesToTheNextCard_answerHidden() {
        val next = review.known()

        assertEquals(italy, next.currentCard)
        assertEquals("2 / 3", next.positionLabel)
        assertFalse(next.isAnswerShown)
    }

    @Test
    fun marking_hasNoEffect_whileTheAnswerIsHidden() {
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun markAgain_bringsTheCardBackAfterTheOthers() {
        val second = review.again()
        assertEquals(italy, second.currentCard)
        assertEquals("2 / 4", second.positionLabel)
        assertFalse(second.isAnswerShown)

        val last = second.known().known()
        assertEquals(france, last.currentCard)
        assertEquals("4 / 4", last.positionLabel)

        val finished = last.known()
        assertNull(finished.currentCard)
        assertEquals("Finished: 3 known, 1 again", finished.summaryLabel)
    }

    @Test
    fun markAgain_bringsTheCardBackOncePerTimeItIsMarked() {
        val second = newReview(listOf(france))!!.again()
        assertEquals(france, second.currentCard)
        assertEquals("2 / 2", second.positionLabel)

        val third = second.again()
        assertEquals(france, third.currentCard)
        assertEquals("3 / 3", third.positionLabel)

        assertEquals("Finished: 1 known, 2 again", third.known().summaryLabel)
    }

    @Test
    fun review_isFinished_whenEveryCardIsKnown() {
        val finished = review.known().known().known()

        assertNull(finished.currentCard)
        assertEquals("Finished: 3 known, 0 again", finished.summaryLabel)
    }

    private fun Review.known() = showAnswer().markKnown()

    private fun Review.again() = showAnswer().markAgain()
}
