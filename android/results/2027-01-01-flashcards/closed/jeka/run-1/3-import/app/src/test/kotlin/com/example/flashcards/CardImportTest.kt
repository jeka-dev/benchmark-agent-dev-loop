package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun import(text: String, vararg existing: Card) = cardsToImport(text, existing.toList())

    @Test
    fun `each line is a card, in the order of the text, without leading and trailing spaces`() {
        assertEquals(
            listOf(Card("two", "2"), Card("one", "1"), Card("three", "3")),
            import(" two ; 2 \none;1\r\nthree;3\n"),
        )
    }

    @Test
    fun `the answer is all that follows the first semicolon`() {
        assertEquals(listOf(Card("vowels", "a; e; i")), import("vowels;a; e; i"))
    }

    @Test
    fun `lines without semicolon, question or answer are ignored`() {
        assertEquals(listOf(Card("one", "1")), import("My cards\n\n;\n ;2\ntwo; \none;1"))
        assertEquals(emptyList<Card>(), import(""))
    }

    @Test
    fun `a question already in the list is ignored, whatever the case`() {
        assertEquals(
            listOf(Card("one", "1")),
            import("ÉTÉ ;summer\none;1", Card("été", "the summer", id = 1)),
        )
    }

    @Test
    fun `a question already in the text is ignored, whatever the case`() {
        assertEquals(listOf(Card("one", "1")), import("one;1\nOne;uno\nONE;1"))
    }

    @Test
    fun `an ignored line doesn't prevent a later one with the same question`() {
        assertEquals(listOf(Card("one", "1")), import("one;\none;1"))
    }

    @Test
    fun `the number of imported cards is singular for one card only`() {
        assertEquals("0 cards imported", importedCountLabel(0))
        assertEquals("1 card imported", importedCountLabel(1))
        assertEquals("2 cards imported", importedCountLabel(2))
    }
}
