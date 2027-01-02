package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val a = Flashcard(1, "A?", "a")
    private val b = Flashcard(2, "B?", "b")
    private val c = Flashcard(3, "C?", "c")

    private fun start(vararg cards: Flashcard) = reviewOf(cards.toList())!!
    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun noReviewWithoutCard() {
        assertNull(reviewOf(emptyList()))
    }

    @Test
    fun startsWithFirstCardAndHiddenAnswer() {
        val review = start(a, b, c)
        assertEquals(a, review.card)
        assertEquals("1 / 3", review.positionText)
        assertFalse(review.answerShown)
        assertTrue(review.showAnswer().answerShown)
    }

    @Test
    fun knownAndAgainGoToNextCardWithHiddenAnswer() {
        for (next in listOf(start(a, b).known(), start(a, b).again())) {
            assertEquals(b, next.card)
            assertFalse(next.answerShown)
        }
    }

    @Test
    fun cardCannotBeMarkedBeforeItsAnswerIsShown() {
        val review = start(a, b)
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        val review = start(a, b, c).again()
        assertEquals("2 / 4", review.positionText)
        val last = review.known().known()
        assertEquals(a, last.card)
        assertEquals("4 / 4", last.positionText)
        val finished = last.known()
        assertNull(finished.card)
        assertEquals("Finished: 3 known, 1 again", finished.summaryText)
    }

    @Test
    fun cardComesBackOncePerTimeItIsMarked() {
        val review = start(a).again().again()
        assertEquals(a, review.card)
        assertEquals("3 / 3", review.positionText)
        val finished = review.known()
        assertNull(finished.card)
        assertEquals("Finished: 1 known, 2 again", finished.summaryText)
    }
}
