package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun `a new card is kept without leading and trailing spaces`() {
        assertEquals(
            Card(question = "Capital of Italy?", answer = "Rome"),
            newCardOrNull("  Capital of Italy? ", " Rome  "),
        )
    }

    @Test
    fun `there is no new card when the question is blank`() {
        assertNull(newCardOrNull("", "Rome"))
        assertNull(newCardOrNull("   ", "Rome"))
    }

    @Test
    fun `there is no new card when the answer is blank`() {
        assertNull(newCardOrNull("Capital of Italy?", ""))
        assertNull(newCardOrNull("Capital of Italy?", "   "))
    }

    @Test
    fun `the number of cards is singular only for one card`() {
        assertEquals("0 cards", cardCountText(0))
        assertEquals("1 card", cardCountText(1))
        assertEquals("2 cards", cardCountText(2))
    }
}
