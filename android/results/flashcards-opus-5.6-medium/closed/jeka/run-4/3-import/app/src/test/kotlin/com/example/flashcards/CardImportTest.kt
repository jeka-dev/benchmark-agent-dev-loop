package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {
    private fun import(text: String, vararg existing: String) =
        cardsToImport(text, existing.toList()).map { it.question to it.answer }

    @Test
    fun `each line is a card, in the order of the text`() {
        val expected = listOf("Peru" to "Lima", "Chile" to "Santiago")
        assertEquals(expected, import("Peru;Lima\nChile;Santiago"))
        assertEquals(expected, import("Peru;Lima\r\nChile;Santiago\r\n"))
    }

    @Test
    fun `the question and the answer are kept without the spaces around`() {
        assertEquals(listOf("Capital of Peru" to "Lima"), import("  Capital of Peru ;  Lima "))
    }

    @Test
    fun `only the first semicolon separates the question from the answer`() {
        assertEquals(listOf("Peru" to "Lima; Cusco before"), import("Peru;Lima; Cusco before"))
    }

    @Test
    fun `lines without semicolon, question or answer are ignored`() {
        assertEquals(listOf("Peru" to "Lima"), import("My cards\n\n;Lima\n  ;Lima\nPeru;\nPeru;  \n;\nPeru;Lima"))
        assertEquals(emptyList<Any>(), import(""))
    }

    @Test
    fun `a question already in the list is ignored, whatever the case`() {
        assertEquals(listOf("Chile" to "Santiago"), import("PÉROU;Lima\nChile;Santiago", "Pérou"))
    }

    @Test
    fun `a question that is earlier in the text is ignored, whatever the case`() {
        assertEquals(listOf("Peru" to "Lima"), import("Peru;Lima\n peru ;Cusco"))
    }

    @Test
    fun `the number of cards imported is singular only for one card`() {
        assertEquals("0 cards imported", importedLabel(0))
        assertEquals("1 card imported", importedLabel(1))
        assertEquals("2 cards imported", importedLabel(2))
    }
}
