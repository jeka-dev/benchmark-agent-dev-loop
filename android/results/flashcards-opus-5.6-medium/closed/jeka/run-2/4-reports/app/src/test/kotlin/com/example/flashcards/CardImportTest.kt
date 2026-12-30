package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun parse(text: String, vararg existing: Card) = parseCards(text, existing.toList())

    @Test
    fun `each line is a card, in the order of the text, without leading and trailing spaces`() {
        val expected = listOf(Card("Two", "dos"), Card("One", "uno"))

        assertEquals(expected, parse(" Two ; dos \nOne;uno"))
        assertEquals(expected, parse("Two;dos\r\nOne;uno\r\n"))
    }

    @Test
    fun `the answer is all that follows the first semicolon`() {
        assertEquals(listOf(Card("Vowels", "a; e; i")), parse("Vowels; a; e; i"))
    }

    @Test
    fun `a line that is not a card is ignored`() {
        assertEquals(listOf(Card("One", "uno")), parse("My cards\n\n;\n ;dos\nTwo; \nOne;uno"))
        assertEquals(emptyList<Card>(), parse(""))
    }

    @Test
    fun `a question already in the list is ignored, whatever the case`() {
        assertEquals(listOf(Card("Two", "dos")), parse("ÉTÉ;summer\nTwo;dos", Card("Été", "summer", id = 1)))
    }

    @Test
    fun `a question earlier in the text is ignored, whatever the case`() {
        assertEquals(listOf(Card("One", "uno")), parse("One;uno\none ;un\nONE;eins"))
    }

    @Test
    fun `an ignored line does not prevent a later card with the same question`() {
        assertEquals(listOf(Card("One", "uno")), parse("One;\nOne;uno"))
    }

    @Test
    fun `the number of imported cards is singular for one card only`() {
        assertEquals("0 cards imported", importText(0))
        assertEquals("1 card imported", importText(1))
        assertEquals("2 cards imported", importText(2))
    }
}
