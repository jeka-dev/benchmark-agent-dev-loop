package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTest {

    @Test
    fun `each line is a card, in the order of the text`() {
        assertEquals(listOf("b" to "2", "a" to "1", "c" to "3"), import("b;2\na;1\r\nc;3\n"))
    }

    @Test
    fun `the answer starts after the first semicolon`() {
        assertEquals(listOf("vowels" to "a; e; i"), import("vowels;a; e; i"))
    }

    @Test
    fun `the question and the answer are kept without their leading and trailing spaces`() {
        assertEquals(listOf("the question" to "the answer"), import("  the question ; the answer  "))
    }

    @Test
    fun `lines that are not a card are ignored`() {
        assertEquals(listOf("a" to "1"), import("no separator\n\n;answer\n  ; answer\nquestion;\nquestion;  \na;1"))
        assertEquals(emptyList<Pair<String, String>>(), import(""))
    }

    @Test
    fun `a question already in the list is ignored, whatever the case`() {
        assertEquals(listOf("new" to "3"), import("PARIS;1\nété;2\nnew;3", existing = listOf("Paris", "Été")))
    }

    @Test
    fun `a question earlier in the text is ignored, whatever the case`() {
        assertEquals(listOf("Paris" to "1", "Rome" to "3"), import("Paris;1\n paris ;2\nRome;3"))
    }

    @Test
    fun `a line that is ignored does not hide a later card with the same question`() {
        assertEquals(listOf("Paris" to "2"), import("Paris;\nParis;2"))
    }

    @Test
    fun `the number of imported cards is singular only for one card`() {
        assertEquals("0 cards imported", importedLabel(0))
        assertEquals("1 card imported", importedLabel(1))
        assertEquals("2 cards imported", importedLabel(2))
    }

    private fun import(text: String, existing: List<String> = emptyList()): List<Pair<String, String>> =
        cardsToImport(text, existing).map { it.question to it.answer }
}
