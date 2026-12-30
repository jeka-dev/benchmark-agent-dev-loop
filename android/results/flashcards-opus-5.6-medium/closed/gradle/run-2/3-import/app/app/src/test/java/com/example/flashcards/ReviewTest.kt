package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val deck = Deck().add("a", "1").add("b", "2").add("c", "3")
    private val start = Review.of(deck)!!

    private fun Review.markKnown() = showAnswer().known()
    private fun Review.markAgain() = showAnswer().again()

    @Test
    fun emptyDeckHasNoReview() {
        assertNull(Review.of(Deck()))
    }

    @Test
    fun reviewStartsOnTheFirstCardWithItsAnswerHidden() {
        assertEquals("a", start.current?.question)
        assertEquals("1 / 3", start.positionLabel)
        assertFalse(start.answerShown)
    }

    @Test
    fun showAnswerStaysOnTheCard() {
        val shown = start.showAnswer()

        assertTrue(shown.answerShown)
        assertEquals("a", shown.current?.question)
        assertEquals("1 / 3", shown.positionLabel)
    }

    @Test
    fun knownGoesToTheNextCardWithItsAnswerHidden() {
        val next = start.markKnown()

        assertEquals("b", next.current?.question)
        assertEquals("2 / 3", next.positionLabel)
        assertFalse(next.answerShown)
    }

    @Test
    fun againGoesToTheNextCardWithItsAnswerHiddenAndGrowsTheTotal() {
        val next = start.markAgain()

        assertEquals("b", next.current?.question)
        assertEquals("2 / 4", next.positionLabel)
        assertFalse(next.answerShown)
    }

    @Test
    fun cardIsNotMarkedWhileItsAnswerIsHidden() {
        assertEquals(start, start.known())
        assertEquals(start, start.again())
    }

    @Test
    fun cardMarkedAgainComesBackAfterTheOthers() {
        val last = start.markAgain().markKnown().markKnown()

        assertEquals("a", last.current?.question)
        assertEquals("4 / 4", last.positionLabel)
        assertEquals("Finished: 3 known, 1 again", last.markKnown().summary)
    }

    @Test
    fun cardComesBackOncePerTimeItIsMarkedAgain() {
        val twice = start.markAgain().markKnown().markKnown().markAgain()

        assertEquals("a", twice.current?.question)
        assertEquals("5 / 5", twice.positionLabel)

        val finished = twice.markKnown()
        assertNull(finished.current)
        assertEquals("Finished: 3 known, 2 again", finished.summary)
    }

    @Test
    fun finishedReviewDoesNotChange() {
        val finished = start.markKnown().markKnown().markKnown()

        assertNull(finished.current)
        assertEquals("Finished: 3 known, 0 again", finished.summary)
        assertEquals(finished, finished.markKnown())
        assertEquals(finished, finished.markAgain())
    }
}
