package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun newCard_removesLeadingAndTrailingSpaces() {
        assertEquals(
            Card(question = "Capital of France?", answer = "Paris, of course"),
            newCard("  Capital of France? ", " Paris, of course  "),
        )
    }

    @Test
    fun newCard_isNull_whenQuestionIsBlank() {
        assertNull(newCard("", "Paris"))
        assertNull(newCard("   ", "Paris"))
    }

    @Test
    fun newCard_isNull_whenAnswerIsBlank() {
        assertNull(newCard("Capital of France?", ""))
        assertNull(newCard("Capital of France?", "   "))
    }

    @Test
    fun cardCountLabel_isSingularForOneCardOnly() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}
