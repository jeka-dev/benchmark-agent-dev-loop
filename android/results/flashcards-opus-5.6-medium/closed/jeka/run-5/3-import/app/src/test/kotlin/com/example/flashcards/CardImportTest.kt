package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {
    private fun import(text: String, vararg existingQuestions: String): List<Pair<String, String>> =
        parseSharedCards(text, existingQuestions.toList()).map { it.question to it.answer }

    @Test
    fun `each line is a card, in the order of the text, without surrounding spaces`() {
        assertEquals(
            listOf("Spain?" to "Madrid", "Italy?" to "Rome", "France?" to "Paris"),
            import(" Spain? ; Madrid \r\nItaly?;Rome\nFrance?;Paris\n"),
        )
    }

    @Test
    fun `the answer is after the first semicolon and can hold others`() {
        assertEquals(listOf("Vowels?" to "a; e; i"), import("Vowels?;a; e; i"))
    }

    @Test
    fun `lines without semicolon, or with a blank question or answer, are ignored`() {
        assertEquals(listOf("Italy?" to "Rome"), import("My cards\n\n;Madrid\n  ;Madrid\nSpain?;\nSpain?;  \n;\nItaly?;Rome"))
    }

    @Test
    fun `a question already in the list is ignored, whatever the case`() {
        assertEquals(listOf("Spain?" to "Madrid"), import("ITALY?;Rome\n été ;summer\nSpain?;Madrid", "Italy?", "ÉTÉ"))
    }

    @Test
    fun `a question earlier in the text is ignored, whatever the case`() {
        assertEquals(listOf("Italy?" to "Rome"), import("Italy?;Rome\nitaly? ;Milan"))
    }

    @Test
    fun `an ignored line does not hide a later card with the same question`() {
        assertEquals(listOf("Italy?" to "Rome"), import("Italy?;\nItaly?;Rome"))
    }

    @Test
    fun `the number of imported cards is singular only for one card`() {
        assertEquals("0 cards imported", importLabel(0))
        assertEquals("1 card imported", importLabel(1))
        assertEquals("2 cards imported", importLabel(2))
    }
}
