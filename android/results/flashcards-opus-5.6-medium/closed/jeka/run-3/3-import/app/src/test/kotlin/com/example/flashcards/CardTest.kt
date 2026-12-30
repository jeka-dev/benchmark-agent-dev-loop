package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CardTest {

    @Test
    fun cardKeepsQuestionAndAnswerWithoutSurroundingSpaces() {
        assertEquals(
            Card(question = "Capital of France?", answer = "The city of Paris"),
            createCard("  Capital of France? ", " The city of Paris  "),
        )
    }

    @Test
    fun noCardWhenQuestionIsBlank() {
        assertNull(createCard("", "Paris"))
        assertNull(createCard("   ", "Paris"))
    }

    @Test
    fun noCardWhenAnswerIsBlank() {
        assertNull(createCard("Capital of France?", ""))
        assertNull(createCard("Capital of France?", "   "))
    }

    @Test
    fun countLabelIsSingularOnlyForOneCard() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}
