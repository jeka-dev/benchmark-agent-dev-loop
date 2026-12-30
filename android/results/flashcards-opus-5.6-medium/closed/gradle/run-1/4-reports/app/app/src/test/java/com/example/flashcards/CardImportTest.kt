package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    @Test
    fun readsOneCardPerLineInTheOrderOfTheText() {
        assertCards("b;1\na;2\r\nc;3", "b" to "1", "a" to "2", "c" to "3")
    }

    @Test
    fun splitsAtTheFirstSemicolon() {
        assertCards("a;1;2;", "a" to "1;2;")
    }

    @Test
    fun trimsQuestionAndAnswer() {
        assertCards("  a b ;  1 2  ", "a b" to "1 2")
    }

    @Test
    fun ignoresLinesWhichAreNotACard() {
        assertCards("")
        assertCards("no separator\n\n;\n ; \n;answer\n  ;answer\nquestion;\nquestion;  \na;1", "a" to "1")
    }

    @Test
    fun ignoresQuestionsAlreadyInTheListWhateverTheCase() {
        assertCards("PARIS;1\nété;2\nRome;3", "Rome" to "3", known = listOf("Paris", "ÉTÉ"))
    }

    @Test
    fun keepsTheFirstOfTheSameQuestionsInTheText() {
        assertCards("a;1\n A ;2\nb;3", "a" to "1", "b" to "3")
    }

    @Test
    fun aRefusedLineDoesNotHideALaterCard() {
        assertCards("a;\na;1", "a" to "1")
    }

    @Test
    fun countsImportedCards() {
        assertEquals("0 cards imported", importedLabel(0))
        assertEquals("1 card imported", importedLabel(1))
        assertEquals("2 cards imported", importedLabel(2))
    }

    private fun assertCards(
        text: String,
        vararg expected: Pair<String, String>,
        known: List<String> = emptyList(),
    ) {
        assertEquals(expected.map { CardDraft(it.first, it.second) }, parseCards(text, known))
    }
}
