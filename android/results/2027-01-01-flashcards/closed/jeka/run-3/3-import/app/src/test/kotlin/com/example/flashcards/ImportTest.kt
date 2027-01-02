package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTest {

    private fun parse(text: String, vararg existing: String): List<Pair<String, String>> =
        parseCards(text, existing.toList()).map { it.question to it.answer }

    @Test
    fun `each line is a card, in the order of the text, without leading and trailing spaces`() {
        assertEquals(listOf("B?" to "b", "A?" to "a"), parse("  B? ; b \r\nA?;a\n"))
    }

    @Test
    fun `the answer is all that follows the first semicolon`() {
        assertEquals(listOf("A?" to "a; b;c"), parse("A?;a; b;c"))
    }

    @Test
    fun `a line without semicolon, or with a blank question or answer, is ignored`() {
        assertEquals(listOf("A?" to "a"), parse("My cards\n\n ;b\nB?; \n;\nA?;a"))
        assertEquals(emptyList<Pair<String, String>>(), parse(""))
    }

    @Test
    fun `a question already in the list is ignored, whatever the case`() {
        assertEquals(listOf("B?" to "b"), parse("état?;x\nB?;b", "État?"))
    }

    @Test
    fun `a question already in the text is ignored, whatever the case`() {
        assertEquals(listOf("Abc?" to "1", "B?" to "b"), parse("Abc?;1\n aBC? ;2\nB?;b"))
    }

    @Test
    fun `an ignored line does not prevent a later card with the same question`() {
        assertEquals(listOf("A?" to "a"), parse("A?;\nA?;a"))
    }

    @Test
    fun `the number of imported cards is singular for one card only`() {
        assertEquals("0 cards imported", importedLabel(0))
        assertEquals("1 card imported", importedLabel(1))
        assertEquals("2 cards imported", importedLabel(2))
    }
}
