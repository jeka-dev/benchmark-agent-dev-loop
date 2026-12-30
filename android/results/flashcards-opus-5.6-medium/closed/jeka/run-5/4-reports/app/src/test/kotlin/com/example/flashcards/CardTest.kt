package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {
    @Test
    fun `a card keeps its question and answer without surrounding spaces`() {
        assertEquals(
            Card(question = "Capital of Italy?", answer = "Rome"),
            createCard("  Capital of Italy? ", " Rome  "),
        )
    }

    @Test
    fun `no card is created when the question is blank`() {
        assertNull(createCard("", "Rome"))
        assertNull(createCard("   ", "Rome"))
    }

    @Test
    fun `no card is created when the answer is blank`() {
        assertNull(createCard("Capital of Italy?", ""))
        assertNull(createCard("Capital of Italy?", "   "))
    }

    @Test
    fun `the number of cards is singular only for one card`() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}
