package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun parse(text: String, vararg existingQuestions: String): List<Pair<String, String>> =
        parseCards(text, existingQuestions.toList()).map { it.question to it.answer }

    @Test
    fun eachLineIsACard_inTheOrderOfTheText() {
        val expected = listOf("B" to "b", "A" to "a", "C" to "c")
        assertEquals(expected, parse("B;b\nA;a\nC;c"))
        assertEquals(expected, parse("B;b\r\nA;a\r\nC;c\r\n"))
    }

    @Test
    fun answerStartsAfterTheFirstSemicolon() {
        assertEquals(listOf("A" to "a;b;c"), parse("A;a;b;c"))
    }

    @Test
    fun leadingAndTrailingSpacesAreRemoved() {
        assertEquals(listOf("A b" to "c d"), parse("  A b ;  c d  "))
    }

    @Test
    fun linesThatAreNotACardAreIgnored() {
        assertEquals(listOf("A" to "a"), parse("My cards\n\n;b\n  ;b\nB;\nB;  \n;\nA;a"))
        assertEquals(emptyList<Pair<String, String>>(), parse(""))
    }

    @Test
    fun questionsAlreadyInTheListAreIgnored_whateverTheCase() {
        assertEquals(listOf("B" to "b"), parse("ÉTÉ ;a\nB;b", "Été"))
    }

    @Test
    fun questionsEarlierInTheTextAreIgnored_whateverTheCase() {
        assertEquals(listOf("Été" to "1", "B" to "b"), parse("Été;1\nÉTÉ;2\nB;b\n été;3"))
    }

    @Test
    fun importedLabel_isSingularOnlyForOneCard() {
        assertEquals("0 cards imported", importedLabel(0))
        assertEquals("1 card imported", importedLabel(1))
        assertEquals("2 cards imported", importedLabel(2))
    }
}
