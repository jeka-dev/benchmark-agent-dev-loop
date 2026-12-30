package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewTest {

    private val deck = Deck().add("Q1", "A1").add("Q2", "A2").add("Q3", "A3")
    private val review = deck.startReview()!!

    private fun Review.known() = showAnswer().markKnown()
    private fun Review.again() = showAnswer().markAgain()

    @Test
    fun doesNotStartWithoutCards() {
        assertNull(Deck().startReview())
    }

    @Test
    fun startsWithTheFirstCardAndItsAnswerHidden() {
        assertEquals("Q1", review.current?.question)
        assertEquals("1 / 3", review.positionLabel)
        assertFalse(review.isAnswerShown)
    }

    @Test
    fun showsTheAnswerOfTheSameCard() {
        val shown = review.showAnswer()

        assertTrue(shown.isAnswerShown)
        assertEquals(review.current, shown.current)
        assertEquals("1 / 3", shown.positionLabel)
    }

    @Test
    fun hidesTheAnswerOfTheNextCard() {
        for (next in listOf(review.known(), review.again())) {
            assertEquals("Q2", next.current?.question)
            assertFalse(next.isAnswerShown)
        }
    }

    @Test
    fun cannotMarkACardWhoseAnswerIsHidden() {
        assertEquals(review, review.markKnown())
        assertEquals(review, review.markAgain())
    }

    @Test
    fun finishesWhenEveryCardIsKnown() {
        val finished = review.known().known().known()

        assertNull(finished.current)
        assertEquals("Finished: 3 known, 0 again", finished.summary)
        assertEquals(finished, finished.showAnswer())
    }

    @Test
    fun bringsBackACardMarkedAgainAfterTheOthers() {
        val marked = review.again()
        assertEquals("2 / 4", marked.positionLabel)

        val last = marked.known().known()
        assertEquals("Q1", last.current?.question)
        assertEquals("4 / 4", last.positionLabel)
        assertEquals("Finished: 3 known, 1 again", last.known().summary)
    }

    @Test
    fun bringsBackACardOncePerTimeItIsMarkedAgain() {
        val single = Deck().add("Q", "A").startReview()!!

        val twice = single.again().again()
        assertEquals("Q", twice.current?.question)
        assertEquals("3 / 3", twice.positionLabel)
        assertEquals("Finished: 1 known, 2 again", twice.known().summary)
    }
}
