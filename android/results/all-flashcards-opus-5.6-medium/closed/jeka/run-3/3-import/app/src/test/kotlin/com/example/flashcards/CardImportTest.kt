package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun import(text: String, vararg existing: Card) = cardsToImport(text, existing.toList())

    @Test
    fun `each line is a card, in the order of the text`() {
        val expected = listOf(Card("Spain", "Madrid"), Card("Italy", "Rome"))

        assertEquals(expected, import("Spain;Madrid\nItaly;Rome"))
        assertEquals(expected, import("Spain;Madrid\r\nItaly;Rome\r\n"))
    }

    @Test
    fun `the question and the answer are kept without leading and trailing spaces`() {
        assertEquals(listOf(Card("Capital of Italy", "Rome")), import("  Capital of Italy ;  Rome "))
    }

    @Test
    fun `the answer is all that follows the first separator`() {
        assertEquals(listOf(Card("Primary colors", "red; yellow; blue")), import("Primary colors; red; yellow; blue"))
    }

    @Test
    fun `lines without separator, question or answer are ignored`() {
        assertEquals(listOf(Card("Italy", "Rome")), import("Capitals\n\n;Paris\n  ;Paris\nFrance;\nFrance;  \nItaly;Rome"))
        assertEquals(emptyList<Card>(), import(""))
    }

    @Test
    fun `questions already in the list are ignored, whatever the case`() {
        val existing = Card("Italy", "Rome", id = 1)

        assertEquals(listOf(Card("Été", "Summer")), import("ITALY;Roma\n italy ;Roma\nÉté;Summer", existing))
        assertEquals(emptyList<Card>(), import("ÉTÉ;Summer", Card("été", "Summer", id = 2)))
    }

    @Test
    fun `questions already in the text are ignored, whatever the case`() {
        assertEquals(listOf(Card("Italy", "Rome")), import("Italy;Rome\nitaly;Roma"))
    }

    @Test
    fun `an ignored line does not prevent a later one with the same question`() {
        assertEquals(listOf(Card("Italy", "Rome")), import("Italy;\nItaly;Rome"))
    }

    @Test
    fun `the number of imported cards is singular only for one card`() {
        assertEquals("0 cards imported", importedText(0))
        assertEquals("1 card imported", importedText(1))
        assertEquals("2 cards imported", importedText(2))
    }
}
