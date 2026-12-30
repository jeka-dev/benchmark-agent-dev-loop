package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun `a card is kept without leading and trailing spaces`() {
        assertEquals(Card("Capital of Peru?", "Lima"), newCard("  Capital of Peru? ", " Lima  "))
    }

    @Test
    fun `there is no card without a question`() {
        assertNull(newCard("", "Lima"))
        assertNull(newCard("   ", "Lima"))
    }

    @Test
    fun `there is no card without an answer`() {
        assertNull(newCard("Capital of Peru?", ""))
        assertNull(newCard("Capital of Peru?", "   "))
    }

    @Test
    fun `the number of cards is singular for one card only`() {
        assertEquals("0 cards", cardCountText(0))
        assertEquals("1 card", cardCountText(1))
        assertEquals("2 cards", cardCountText(2))
    }
}
