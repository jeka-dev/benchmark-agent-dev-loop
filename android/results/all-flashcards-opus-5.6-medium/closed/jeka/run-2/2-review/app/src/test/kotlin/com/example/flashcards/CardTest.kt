package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun `a new card is kept without its leading and trailing spaces`() {
        assertEquals(
            Card(question = "Capital of France?", answer = "Paris"),
            newCard("  Capital of France? ", " Paris  "),
        )
    }

    @Test
    fun `there is no new card when the question is blank`() {
        assertNull(newCard("", "Paris"))
        assertNull(newCard("  ", "Paris"))
    }

    @Test
    fun `there is no new card when the answer is blank`() {
        assertNull(newCard("Capital of France?", ""))
        assertNull(newCard("Capital of France?", "  "))
    }

    @Test
    fun `the number of cards is singular only for one card`() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}
