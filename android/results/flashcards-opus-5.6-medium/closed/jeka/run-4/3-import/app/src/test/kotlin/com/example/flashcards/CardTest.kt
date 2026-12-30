package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {
    @Test
    fun `a new card keeps its question and its answer without the spaces around`() {
        assertEquals(
            Card(question = "Capital of Peru?", answer = "Lima, on the coast"),
            newCard("  Capital of Peru? ", " Lima, on the coast  "),
        )
    }

    @Test
    fun `there is no new card when the question is blank`() {
        assertNull(newCard("", "Lima"))
        assertNull(newCard("  ", "Lima"))
    }

    @Test
    fun `there is no new card when the answer is blank`() {
        assertNull(newCard("Capital of Peru?", ""))
        assertNull(newCard("Capital of Peru?", "  "))
    }

    @Test
    fun `the number of cards is singular only for one card`() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}
