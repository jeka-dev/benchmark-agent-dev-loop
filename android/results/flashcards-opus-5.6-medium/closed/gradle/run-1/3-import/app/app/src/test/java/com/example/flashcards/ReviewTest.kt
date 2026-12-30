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
    private val start = Review(listOf(a, b, c))

    @Test
    fun startsOnTheFirstCardWithItsAnswerHidden() {
        assertEquals(a, start.card)
        assertEquals("1 / 3", start.positionLabel)
        assertFalse(start.answerShown)
    }

    @Test
    fun showsTheAnswerOfTheSameCard() {
        val review = start.showAnswer()

        assertTrue(review.answerShown)
        assertEquals(a, review.card)
        assertEquals("1 / 3", review.positionLabel)
    }

    @Test
    fun hidesTheAnswerOfTheNextCard() {
        for (review in listOf(start.known(), start.again())) {
            assertEquals(b, review.card)
            assertFalse(review.answerShown)
        }
    }

    @Test
    fun finishesWhenEveryCardIsKnown() {
        val review = start.known().known().known()

        assertNull(review.card)
        assertEquals("Finished: 3 known, 0 again", review.summary)
    }

    @Test
    fun bringsACardMarkedAgainBackAfterTheOthers() {
        val last = start.again().known().known()

        assertEquals(a, last.card)
        assertEquals("4 / 4", last.positionLabel)
        assertEquals("Finished: 3 known, 1 again", last.known().summary)
    }

    @Test
    fun bringsACardBackOncePerTimeItIsMarkedAgain() {
        val review = Review(listOf(a)).again().again()

        assertEquals(a, review.card)
        assertEquals("3 / 3", review.positionLabel)
        assertNull(review.known().card)
        assertEquals("Finished: 1 known, 2 again", review.known().summary)
    }

    @Test
    fun ignoresMarksWhileTheAnswerIsHidden() {
        assertEquals(start, start.markKnown())
        assertEquals(start, start.markAgain())
    }

    private fun Review.known() = showAnswer().markKnown()

    private fun Review.again() = showAnswer().markAgain()
}
