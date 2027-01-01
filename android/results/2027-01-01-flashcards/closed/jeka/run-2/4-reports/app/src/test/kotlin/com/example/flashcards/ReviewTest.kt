package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val a = Card(1, "A?", "a")
    private val b = Card(2, "B?", "b")
    private val c = Card(3, "C?", "c")

    private fun review(vararg cards: Card): Review = newReview(cards.toList())!!
    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun newReview_needsACard() {
        assertNull(newReview(emptyList()))
    }

    @Test
    fun newReview_startsWithTheFirstCardAndItsAnswerHidden() {
        val review = review(a, b, c)
        assertEquals(a, review.card)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.answerShown)
    }

    @Test
    fun knownAndAgain_goToTheNextCardWithItsAnswerHidden() {
        assertTrue(review(a, b).showAnswer().answerShown)
        for (next in listOf(review(a, b).known(), review(a, b).again())) {
            assertEquals(b, next.card)
            assertFalse(next.answerShown)
        }
    }

    @Test
    fun knownAndAgain_doNothingWhileTheAnswerIsHidden() {
        val review = review(a, b)
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun cardMarkedAgain_comesBackAfterTheOthers() {
        val review = review(a, b, c).again().known().known()
        assertEquals(a, review.card)
        assertEquals("4 / 4", review.positionLabel)
        assertEquals("Finished: 3 known, 1 again", review.known().summaryLabel)
    }

    @Test
    fun cardMarkedAgainTwice_comesBackTwice() {
        val review = review(a).again().again()
        assertEquals(a, review.card)
        assertEquals("3 / 3", review.positionLabel)
        assertEquals("Finished: 1 known, 2 again", review.known().summaryLabel)
    }

    @Test
    fun review_isFinishedWhenEveryCardIsKnown() {
        val review = review(a, b).known().known()
        assertNull(review.card)
        assertEquals("Finished: 2 known, 0 again", review.summaryLabel)
        assertEquals(review, review.showAnswer())
    }
}
