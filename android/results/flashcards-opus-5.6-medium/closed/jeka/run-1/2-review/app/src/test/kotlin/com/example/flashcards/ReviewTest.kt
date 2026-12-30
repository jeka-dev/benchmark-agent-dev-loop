package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val threeCards = Review(queue = listOf(1, 2, 3))

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun startReview_isNullWithoutCards() {
        assertNull(startReview(emptyList()))
    }

    @Test
    fun startReview_showsFirstCardWithoutItsAnswer() {
        val review = startReview(listOf(Card(5, "Q5", "A5"), Card(7, "Q7", "A7")))!!

        assertEquals(5L, review.currentId)
        assertEquals("1 / 2", review.positionText)
        assertFalse(review.answerShown)
    }

    @Test
    fun markKnownOrAgain_goesToNextCardWithoutItsAnswer() {
        assertTrue(threeCards.showAnswer().answerShown)
        for (next in listOf(threeCards.known(), threeCards.again())) {
            assertEquals(2L, next.currentId)
            assertFalse(next.answerShown)
        }
    }

    @Test
    fun markKnownOrAgain_doesNothingWhileAnswerIsHidden() {
        assertEquals(threeCards, threeCards.markKnown())
        assertEquals(threeCards, threeCards.markAgain())
    }

    @Test
    fun everyCardKnown_finishesTheReview() {
        val finished = threeCards.known().known().known()

        assertNull(finished.currentId)
        assertEquals("Finished: 3 known, 0 again", finished.summaryText)
    }

    @Test
    fun cardMarkedAgain_comesBackAfterTheOthers() {
        val last = threeCards.known().again().known()

        assertEquals(2L, last.currentId)
        assertEquals("4 / 4", last.positionText)
        assertEquals("Finished: 3 known, 1 again", last.known().summaryText)
    }

    @Test
    fun cardMarkedAgainTwice_comesBackTwice() {
        val last = Review(queue = listOf(1)).again().again()

        assertEquals(1L, last.currentId)
        assertEquals("3 / 3", last.positionText)
        assertEquals("Finished: 1 known, 2 again", last.known().summaryText)
    }

    @Test
    fun withoutDeleted_skipsRemainingCardsThatNoLongerExist() {
        val review = threeCards.known().showAnswer().withoutDeleted(setOf(1, 3))

        assertEquals(3L, review.currentId)
        assertEquals("2 / 2", review.positionText)
        assertFalse(review.answerShown)
    }
}
