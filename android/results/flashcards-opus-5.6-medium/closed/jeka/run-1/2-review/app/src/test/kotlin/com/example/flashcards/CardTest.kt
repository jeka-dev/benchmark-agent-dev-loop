package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun newCard_removesLeadingAndTrailingSpaces() {
        assertEquals(
            Card(question = "Capital of France?", answer = "Paris"),
            newCard("  Capital of France? ", " Paris  "),
        )
    }

    @Test
    fun newCard_isNullWhenQuestionIsBlank() {
        assertNull(newCard("", "Paris"))
        assertNull(newCard("   ", "Paris"))
    }

    @Test
    fun newCard_isNullWhenAnswerIsBlank() {
        assertNull(newCard("Capital of France?", ""))
        assertNull(newCard("Capital of France?", "   "))
    }

    @Test
    fun cardCountText_isSingularOnlyForOne() {
        assertEquals("0 cards", cardCountText(0))
        assertEquals("1 card", cardCountText(1))
        assertEquals("2 cards", cardCountText(2))
    }
}
