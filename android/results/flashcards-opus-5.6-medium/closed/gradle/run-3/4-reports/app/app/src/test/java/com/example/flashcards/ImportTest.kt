package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class ImportTest {

    private fun Deck.texts() = cards.map { it.question to it.answer }

    @Test
    fun addsACardPerLineAtTheEndInTheOrderOfTheText() {
        val deck = Deck().add("Q1", "A1").import("Q3;A3\nQ2;A2")

        assertEquals(listOf("Q1" to "A1", "Q3" to "A3", "Q2" to "A2"), deck.texts())
        assertEquals(listOf(1L, 2L, 3L), deck.cards.map { it.id })
    }

    @Test
    fun splitsTheLineAtTheFirstSemicolon() {
        assertEquals(listOf("Q" to "A;B;"), Deck().import("Q;A;B;").texts())
    }

    @Test
    fun removesLeadingAndTrailingSpaces() {
        assertEquals(listOf("the question" to "the answer"), Deck().import("  the question ; the answer  ").texts())
    }

    @Test
    fun acceptsTheLineEndingsOfWindows() {
        assertEquals(listOf("Q1" to "A1", "Q2" to "A2"), Deck().import("Q1;A1\r\nQ2;A2\r\n").texts())
    }

    @Test
    fun ignoresTheLinesThatAreNotACard() {
        assertEquals(Deck(), Deck().import(""))
        assertEquals(Deck(), Deck().import("no separator\n\n;answer\n  ;answer\nquestion;\nquestion;  \n;"))
    }

    @Test
    fun ignoresAQuestionAlreadyInTheListWhateverTheCase() {
        val deck = Deck().add("Été", "Summer")

        assertEquals(deck, deck.import("Été;1\n ÉTÉ ;2\nété;3"))
    }

    @Test
    fun ignoresAQuestionEarlierInTheTextWhateverTheCase() {
        assertEquals(listOf("Hello" to "1"), Deck().import("Hello;1\nHELLO;2\nhello;3").texts())
    }

    @Test
    fun anIgnoredLineDoesNotHideALaterCard() {
        assertEquals(listOf("Q" to "A"), Deck().import("Q;\nQ;A").texts())
    }

    @Test
    fun tellsHowManyCardsAreImported() {
        assertEquals("0 cards imported", Deck.importedLabel(0))
        assertEquals("1 card imported", Deck.importedLabel(1))
        assertEquals("2 cards imported", Deck.importedLabel(2))
    }
}
