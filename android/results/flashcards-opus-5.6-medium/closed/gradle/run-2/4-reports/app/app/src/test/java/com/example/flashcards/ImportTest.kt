package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTest {

    /** The question and the answer of each card. */
    private val Deck.texts get() = cards.map { it.question to it.answer }

    @Test
    fun cardsAreAddedAtTheEndInTheOrderOfTheText() {
        val deck = Deck().add("z", "0").import("b;1\na;2")

        assertEquals(listOf("z" to "0", "b" to "1", "a" to "2"), deck.texts)
        assertEquals(3, deck.cards.distinctBy { it.id }.size)
    }

    @Test
    fun onlyTheFirstSemicolonSeparates() {
        assertEquals(listOf("a" to "1; 2;"), Deck().import("a;1; 2;").texts)
    }

    @Test
    fun textsAreTrimmed() {
        assertEquals(listOf("a b" to "1 2"), Deck().import("  a b ;  1 2 ").texts)
    }

    @Test
    fun windowsLineEndsAreAccepted() {
        assertEquals(listOf("a" to "1", "b" to "2"), Deck().import("a;1\r\nb;2\r\n").texts)
    }

    @Test
    fun linesWithoutSemicolonOrWithABlankTextAreIgnored() {
        val deck = Deck().import("title\n\n;1\n  ;1\na;\na;  \n;\nb;2")

        assertEquals(listOf("b" to "2"), deck.texts)
    }

    @Test
    fun questionsAlreadyInTheListAreIgnoredWhateverTheCase() {
        val deck = Deck().add("Été", "summer")

        assertEquals(deck, deck.import("Été;1\n éTÉ ;2"))
    }

    @Test
    fun questionsEarlierInTheTextAreIgnoredWhateverTheCase() {
        assertEquals(listOf("One" to "1", "two" to "2"), Deck().import("One;1\ntwo;2\nONE;3").texts)
    }

    @Test
    fun ignoredLineDoesNotHideALaterCard() {
        assertEquals(listOf("a" to "1"), Deck().import("a;\na;1").texts)
    }

    @Test
    fun importLabelAgreesWithTheNumberOfCards() {
        assertEquals("0 cards imported", importLabel(0))
        assertEquals("1 card imported", importLabel(1))
        assertEquals("2 cards imported", importLabel(2))
    }
}
