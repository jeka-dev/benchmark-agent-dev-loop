package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val review = startReview(listOf(7L, 3L, 5L).map { Card(it, "question $it", "answer $it") })!!

    @Test
    fun noReviewWithoutCard() {
        assertNull(startReview(emptyList()))
    }

    @Test
    fun reviewStartsWithFirstCardAndHiddenAnswer() {
        assertEquals(7L, review.currentCardId)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.answerShown)
    }

    @Test
    fun showingAnswerStaysOnTheCard() {
        val shown = review.showAnswer()

        assertTrue(shown.answerShown)
        assertEquals(7L, shown.currentCardId)
        assertEquals("1 / 3", shown.positionLabel)
    }

    @Test
    fun knownAndAgainGoToNextCardWithHiddenAnswer() {
        val known = review.showAnswer().known()
        val again = review.showAnswer().again()

        assertEquals(3L, known.currentCardId)
        assertEquals("2 / 3", known.positionLabel)
        assertFalse(known.answerShown)
        assertEquals(3L, again.currentCardId)
        assertEquals("2 / 4", again.positionLabel)
        assertFalse(again.answerShown)
    }

    @Test
    fun reviewFinishesWhenEveryCardIsKnown() {
        val finished = review.known().known().known()

        assertTrue(finished.isFinished)
        assertNull(finished.currentCardId)
        assertEquals("Finished: 3 known, 0 again", finished.finishedLabel)
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        val last = review.again().known().known()

        assertEquals(7L, last.currentCardId)
        assertEquals("4 / 4", last.positionLabel)
        assertFalse(last.isFinished)
        assertEquals("Finished: 3 known, 1 again", last.known().finishedLabel)
    }

    @Test
    fun cardComesBackOncePerTimeItIsMarkedAgain() {
        val markedTwice = review.again().known().known().again()

        assertEquals(7L, markedTwice.currentCardId)
        assertEquals("5 / 5", markedTwice.positionLabel)
        assertTrue(markedTwice.known().isFinished)
        assertEquals("Finished: 3 known, 2 again", markedTwice.known().finishedLabel)
    }
}
