package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private val rome = Card(question = "Capital of Italy?", answer = "Rome")
    private val madrid = Card(question = "Capital of Spain?", answer = "Madrid")

    @Test
    fun `each line is a card, in the order of the text, without leading and trailing spaces`() {
        assertEquals(
            listOf(rome, madrid),
            cardsToImport("  Capital of Italy? ; Rome \r\nCapital of Spain?;Madrid\n", emptyList()),
        )
    }

    @Test
    fun `only the first semicolon separates the question from the answer`() {
        assertEquals(listOf(Card(question = "Vowels?", answer = "a; e; i")), cardsToImport("Vowels?;a; e; i", emptyList()))
    }

    @Test
    fun `lines without semicolon, or with a blank side, are ignored`() {
        assertEquals(
            listOf(rome),
            cardsToImport("My cards\n\n;\n ;Paris\nCapital of France?; \nCapital of Italy?;Rome", emptyList()),
        )
    }

    @Test
    fun `questions already in the list are ignored, whatever the case`() {
        assertEquals(
            listOf(madrid),
            cardsToImport("CAPITAL of italy?;Roma\nCapital of Spain?;Madrid", listOf("Capital of Italy?")),
        )
        assertEquals(emptyList<Card>(), cardsToImport("ÉTÉ ΟΔΟΣ;summer", listOf("été οδος")))
    }

    @Test
    fun `questions earlier in the text are ignored, whatever the case`() {
        assertEquals(listOf(rome), cardsToImport("Capital of Italy?;Rome\ncapital of italy? ;Roma", emptyList()))
    }

    @Test
    fun `a question of an ignored line can come later in the text`() {
        assertEquals(listOf(rome), cardsToImport("Capital of Italy?;\nCapital of Italy?;Rome", emptyList()))
    }

    @Test
    fun `the number of imported cards is singular only for one card`() {
        assertEquals("0 cards imported", importLabel(0))
        assertEquals("1 card imported", importLabel(1))
        assertEquals("2 cards imported", importLabel(2))
    }
}
