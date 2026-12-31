package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTest {

    private fun import(text: String, vararg existingQuestions: String): List<Pair<String, String>> =
        cardsToImport(text, existingQuestions.toList()).map { it.question to it.answer }

    @Test
    fun `each line is a card, in the order of the text`() {
        val expected = listOf("Spain" to "Madrid", "Italy" to "Rome")
        assertEquals(expected, import("Spain;Madrid\nItaly;Rome"))
        assertEquals(expected, import("Spain;Madrid\r\nItaly;Rome\r\n"))
    }

    @Test
    fun `questions and answers are kept without leading and trailing spaces`() {
        assertEquals(listOf("Capital of Italy?" to "Rome"), import("  Capital of Italy? ;  Rome "))
    }

    @Test
    fun `the answer is all that follows the first semicolon`() {
        assertEquals(listOf("Colors" to "red; green;"), import("Colors;red; green;"))
    }

    @Test
    fun `lines without semicolon, question or answer are ignored`() {
        assertEquals(listOf("Italy" to "Rome"), import("My cards\n\n;\n ;Paris\nFrance; \nItaly;Rome"))
        assertEquals(emptyList<Pair<String, String>>(), import(""))
    }

    @Test
    fun `questions already in the list are ignored, whatever the case`() {
        assertEquals(listOf("Spain" to "Madrid"), import("ITALY ;Rome\nSpain;Madrid\nété;summer", "Italy", "ÉTÉ"))
    }

    @Test
    fun `questions found earlier in the text are ignored, whatever the case`() {
        assertEquals(listOf("Italy" to "Rome"), import("Italy;Rome\nitaly;Milan"))
    }

    @Test
    fun `an ignored line does not hide a later one with the same question`() {
        assertEquals(listOf("Italy" to "Rome"), import("Italy;\nItaly;Rome"))
    }

    @Test
    fun `the number of imported cards is singular only for one card`() {
        assertEquals("0 cards imported", importedText(0))
        assertEquals("1 card imported", importedText(1))
        assertEquals("2 cards imported", importedText(2))
    }
}
