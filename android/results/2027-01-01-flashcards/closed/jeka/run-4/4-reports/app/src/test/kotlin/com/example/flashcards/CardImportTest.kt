package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun import(text: String, vararg existing: String) =
        cardsToImport(text, existing.toList()).map { it.question to it.answer }

    @Test
    fun eachLineIsACardInTheOrderOfTheText() {
        assertEquals(listOf("B" to "2", "A" to "1", "C" to "3"), import("B;2\nA;1\r\nC;3\n"))
    }

    @Test
    fun textsAreTrimmedAndSplitAtFirstSemicolon() {
        assertEquals(listOf("A" to "1; 2;"), import("  A ;  1; 2; "))
    }

    @Test
    fun linesThatAreNotACardAreIgnored() {
        assertEquals(listOf("A" to "1"), import("My cards\n\n;2\n  ;2\nB;\nB;  \n;\nA;1"))
        assertEquals(emptyList<Pair<String, String>>(), import(""))
    }

    @Test
    fun questionsAlreadyInTheListAreIgnoredWhateverTheCase() {
        assertEquals(listOf("B" to "2"), import("ÉTÉ;1\nB;2", "été"))
    }

    @Test
    fun questionsEarlierInTheTextAreIgnoredWhateverTheCase() {
        assertEquals(listOf("Abc" to "1"), import("Abc;1\n aBC ;2"))
    }

    @Test
    fun ignoredLineDoesNotHideALaterCardWithTheSameQuestion() {
        assertEquals(listOf("A" to "1"), import("A;\nA;1"))
    }

    @Test
    fun importedCountIsSingularForOneCardOnly() {
        assertEquals("0 cards imported", importedText(0))
        assertEquals("1 card imported", importedText(1))
        assertEquals("2 cards imported", importedText(2))
    }
}
