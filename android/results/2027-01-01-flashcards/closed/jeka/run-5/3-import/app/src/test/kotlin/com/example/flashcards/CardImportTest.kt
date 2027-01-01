package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun import(text: String, vararg existingQuestions: String) =
        newCardsFromText(text, existingQuestions.toList()).map { it.question to it.answer }

    @Test
    fun `each line is a card, in the order of the text`() {
        assertEquals(listOf("B" to "2", "A" to "1", "C" to "3"), import("B;2\nA;1\r\nC;3\n"))
    }

    @Test
    fun `the question stops at the first semicolon`() {
        assertEquals(listOf("A" to "1; 2;3"), import("A;1; 2;3"))
    }

    @Test
    fun `texts are kept without leading and trailing spaces`() {
        assertEquals(listOf("A a" to "1 1"), import("  A a ;  1 1  "))
    }

    @Test
    fun `lines without semicolon, question or answer are ignored`() {
        assertEquals(listOf("A" to "1"), import("My cards\n\n;\n ;2\nB; \nA;1"))
        assertEquals(emptyList<Pair<String, String>>(), import(""))
    }

    @Test
    fun `a question already in the list is ignored, whatever the case`() {
        assertEquals(listOf("B" to "2"), import(" ÉTÉ ;summer\nB;2", "Été"))
    }

    @Test
    fun `a question earlier in the text is ignored, whatever the case`() {
        assertEquals(listOf("One" to "1", "Two" to "2"), import("One;1\nTwo;2\nONE ;3"))
    }

    @Test
    fun `an ignored line does not prevent a later one with the same question`() {
        assertEquals(listOf("A" to "1"), import("A;\nA;1"))
    }

    @Test
    fun `the number of imported cards is singular only for one card`() {
        assertEquals("0 cards imported", importedCountText(0))
        assertEquals("1 card imported", importedCountText(1))
        assertEquals("2 cards imported", importedCountText(2))
    }
}
