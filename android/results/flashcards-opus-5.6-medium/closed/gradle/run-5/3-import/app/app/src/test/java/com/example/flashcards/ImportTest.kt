package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTest {

    private val store = InMemoryCardStore()
    private val deck = Deck(store)

    private fun sides() = deck.cards.map { it.question to it.answer }

    @Test
    fun `adds the cards at the end of the list, in the order of the text`() {
        deck.add("z", "0")

        assertEquals(2, deck.importText("b;1\na;2"))

        assertEquals(listOf("z" to "0", "b" to "1", "a" to "2"), sides())
        assertEquals(deck.cards, store.load())
    }

    @Test
    fun `splits a line at its first semicolon`() {
        deck.importText("a;1;2;")

        assertEquals(listOf("a" to "1;2;"), sides())
    }

    @Test
    fun `trims both sides, whatever the line endings`() {
        deck.importText("  a ; 1  \r\n\tb;2\r\n")

        assertEquals(listOf("a" to "1", "b" to "2"), sides())
    }

    @Test
    fun `ignores the lines which are not a card`() {
        assertEquals(1, deck.importText("title\n\n;1\n  ;1\na;\na;  \n;\na;1"))

        assertEquals(listOf("a" to "1"), sides())
    }

    @Test
    fun `ignores a question already in the list, whatever the case`() {
        deck.add("Été", "summer")

        assertEquals(0, deck.importText("été;x\n ÉTÉ ;y"))

        assertEquals(listOf("Été" to "summer"), sides())
    }

    @Test
    fun `ignores a question found earlier in the text, whatever the case`() {
        assertEquals(2, deck.importText("a;1\nA;2\nb;3\na;4"))

        assertEquals(listOf("a" to "1", "b" to "3"), sides())
    }

    @Test
    fun `a line ignored for its blank answer does not hide a later one`() {
        assertEquals(1, deck.importText("a; \na;1"))
    }

    @Test
    fun `imports nothing from an empty text`() {
        assertEquals(0, deck.importText(""))
    }

    @Test
    fun `tells how many cards were imported`() {
        assertEquals("0 cards imported", importLabel(0))
        assertEquals("1 card imported", importLabel(1))
        assertEquals("2 cards imported", importLabel(2))
    }
}
