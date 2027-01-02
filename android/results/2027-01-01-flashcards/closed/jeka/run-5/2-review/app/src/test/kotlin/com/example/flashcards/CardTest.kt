package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun `a new card keeps its texts without leading and trailing spaces`() {
        assertEquals(
            Card(question = "Capital of France?", answer = "Paris, of course"),
            newCardOrNull("  Capital of France? ", " Paris, of course  "),
        )
    }

    @Test
    fun `there is no new card when the question is blank`() {
        assertNull(newCardOrNull("", "Paris"))
        assertNull(newCardOrNull("   ", "Paris"))
    }

    @Test
    fun `there is no new card when the answer is blank`() {
        assertNull(newCardOrNull("Capital of France?", ""))
        assertNull(newCardOrNull("Capital of France?", "   "))
    }

    @Test
    fun `the number of cards is singular only for one card`() {
        assertEquals("0 cards", cardCountText(0))
        assertEquals("1 card", cardCountText(1))
        assertEquals("2 cards", cardCountText(2))
    }
}
