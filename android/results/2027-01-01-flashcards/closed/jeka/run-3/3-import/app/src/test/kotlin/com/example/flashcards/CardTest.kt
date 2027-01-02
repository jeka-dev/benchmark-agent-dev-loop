package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun `a new card has its question and answer without leading and trailing spaces`() {
        assertEquals(
            Card(question = "Capital of France?", answer = "Paris, of course"),
            newCard("  Capital of France? ", " Paris, of course  "),
        )
    }

    @Test
    fun `there is no new card when the question is blank`() {
        assertNull(newCard("", "Paris"))
        assertNull(newCard("   ", "Paris"))
    }

    @Test
    fun `there is no new card when the answer is blank`() {
        assertNull(newCard("Capital of France?", ""))
        assertNull(newCard("Capital of France?", "   "))
    }

    @Test
    fun `the number of cards is singular for one card only`() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}
