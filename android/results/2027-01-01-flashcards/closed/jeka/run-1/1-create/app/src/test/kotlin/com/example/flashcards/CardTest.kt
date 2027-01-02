package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun `a new card is kept without leading and trailing spaces`() {
        assertEquals(Card("Capital of Italy?", "Rome"), newCard("  Capital of Italy? ", " Rome  "))
    }

    @Test
    fun `there is no new card when the question or the answer is blank`() {
        assertNull(newCard("", "Rome"))
        assertNull(newCard("  ", "Rome"))
        assertNull(newCard("Capital of Italy?", ""))
        assertNull(newCard("Capital of Italy?", "  "))
    }

    @Test
    fun `the number of cards is singular for one card only`() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}
