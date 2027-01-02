package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlashcardTest {

    @Test
    fun cardKeepsTextsWithoutLeadingAndTrailingSpaces() {
        assertEquals(
            Flashcard(question = "Capital of France?", answer = "Paris, of course"),
            flashcardOf("  Capital of France? ", " Paris, of course  "),
        )
    }

    @Test
    fun noCardWhenQuestionIsBlank() {
        assertNull(flashcardOf("", "Paris"))
        assertNull(flashcardOf("   ", "Paris"))
    }

    @Test
    fun noCardWhenAnswerIsBlank() {
        assertNull(flashcardOf("Capital of France?", ""))
        assertNull(flashcardOf("Capital of France?", "   "))
    }

    @Test
    fun countIsSingularForOneCardOnly() {
        assertEquals("0 cards", cardCountText(0))
        assertEquals("1 card", cardCountText(1))
        assertEquals("2 cards", cardCountText(2))
    }
}
