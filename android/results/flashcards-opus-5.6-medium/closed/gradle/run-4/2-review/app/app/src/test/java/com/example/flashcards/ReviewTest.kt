package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val france = Flashcard(1, "Capital of France?", "Paris")
    private val italy = Flashcard(2, "Capital of Italy?", "Rome")
    private val spain = Flashcard(3, "Capital of Spain?", "Madrid")
    private val start = reviewOf(listOf(france, italy, spain))!!

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun thereIsNoReviewWithoutCard() {
        assertNull(reviewOf(emptyList()))
    }

    @Test
    fun reviewStartsWithTheFirstCardAndItsAnswerHidden() {
        assertEquals(france, start.card)
        assertEquals("1 / 3", start.positionText)
        assertFalse(start.answerShown)
        assertTrue(start.showAnswer().answerShown)
    }

    @Test
    fun bothMarksGoToTheNextCardWithItsAnswerHidden() {
        for (next in listOf(start.known(), start.again())) {
            assertEquals(italy, next.card)
            assertFalse(next.answerShown)
        }
    }

    @Test
    fun marksAreIgnoredWhileTheAnswerIsHidden() {
        assertEquals(start, start.markKnown())
        assertEquals(start, start.markAgain())
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        val last = start.again().known().known()

        assertEquals(france, last.card)
        assertEquals("4 / 4", last.positionText)
        assertEquals("Finished: 3 known, 1 again", last.known().summaryText)
    }

    @Test
    fun cardComesBackOncePerTimeItIsMarkedAgain() {
        val finished = reviewOf(listOf(france))!!.again().again().known()

        assertNull(finished.card)
        assertEquals("Finished: 1 known, 2 again", finished.summaryText)
    }

    @Test
    fun reviewWhereEveryCardIsKnownFinishesAfterTheLastOne() {
        val finished = start.known().known().known()

        assertNull(finished.card)
        assertEquals("Finished: 3 known, 0 again", finished.summaryText)
    }
}
