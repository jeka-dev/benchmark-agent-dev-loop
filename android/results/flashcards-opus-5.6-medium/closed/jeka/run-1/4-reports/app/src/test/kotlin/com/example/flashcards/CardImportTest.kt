package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun import(text: String, vararg existing: String): List<Pair<String, String>> =
        cardsToImport(text, existing.toList()).map { it.question to it.answer }

    @Test
    fun eachLineIsACard_inTheOrderOfTheText() {
        val expected = listOf("Q2" to "A2", "Q1" to "A1")

        assertEquals(expected, import("Q2;A2\nQ1;A1\n"))
        assertEquals(expected, import("Q2;A2\r\nQ1;A1"))
    }

    @Test
    fun spacesAroundQuestionAndAnswerAreRemoved() {
        assertEquals(listOf("Q 1" to "A 1"), import("  Q 1 ;  A 1  "))
    }

    @Test
    fun answerIsAllThatFollowsTheFirstSemicolon() {
        assertEquals(listOf("Q" to "A;B;"), import("Q;A;B;"))
    }

    @Test
    fun linesThatAreNotACardAreIgnored() {
        assertEquals(listOf("Q" to "A"), import("My cards\n\n;A1\n  ;A2\nQ3;\nQ4;  \n;\nQ;A"))
        assertEquals(emptyList<Any>(), import(""))
    }

    @Test
    fun questionAlreadyInTheListIsIgnored_whateverTheCase() {
        assertEquals(listOf("New" to "3"), import("PARIS;1\n été ;2\nNew;3", "Paris", "Été"))
    }

    @Test
    fun questionEarlierInTheTextIsIgnored_whateverTheCase() {
        assertEquals(listOf("Paris" to "1"), import("Paris;1\nparis;2\nPARIS;3"))
    }

    @Test
    fun ignoredLineDoesNotHideALaterCardWithTheSameQuestion() {
        assertEquals(listOf("Q" to "A"), import("Q;\nQ;A"))
    }

    @Test
    fun importedCountText_isSingularOnlyForOne() {
        assertEquals("0 cards imported", importedCountText(0))
        assertEquals("1 card imported", importedCountText(1))
        assertEquals("2 cards imported", importedCountText(2))
    }
}
