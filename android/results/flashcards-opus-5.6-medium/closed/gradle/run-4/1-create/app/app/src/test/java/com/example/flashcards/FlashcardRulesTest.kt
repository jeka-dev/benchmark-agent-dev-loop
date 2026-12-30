package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FlashcardRulesTest {

    @Test
    fun textsAreKeptWithoutLeadingAndTrailingSpaces() {
        assertEquals(
            CardDraft("Capital of France?", "Paris, on the Seine"),
            cardDraftOf("  Capital of France? ", " Paris, on the Seine  "),
        )
    }

    @Test
    fun cardWithBlankQuestionIsRefused() {
        assertNull(cardDraftOf("", "Paris"))
        assertNull(cardDraftOf("   ", "Paris"))
    }

    @Test
    fun cardWithBlankAnswerIsRefused() {
        assertNull(cardDraftOf("Capital of France?", ""))
        assertNull(cardDraftOf("Capital of France?", "   "))
    }

    @Test
    fun countIsSingularForOneCardOnly() {
        assertEquals("0 cards", cardCountText(0))
        assertEquals("1 card", cardCountText(1))
        assertEquals("2 cards", cardCountText(2))
    }
}
