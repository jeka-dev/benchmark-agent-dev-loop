package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    @Test
    fun eachLineIsACard_inTheOrderOfTheText() {
        assertEquals(
            listOf(Card(question = "Q2", answer = "A2"), Card(question = "Q1", answer = "A1")),
            cardsToImport("Q2;A2\r\nQ1;A1\n", emptyList()),
        )
    }

    @Test
    fun questionEndsAtTheFirstSemicolon() {
        assertEquals(listOf(Card(question = "Q", answer = "A; B;")), cardsToImport("Q;A; B;", emptyList()))
    }

    @Test
    fun leadingAndTrailingSpacesAreRemoved() {
        assertEquals(listOf(Card(question = "Q 1", answer = "A 1")), cardsToImport("  Q 1 ;  A 1  ", emptyList()))
    }

    @Test
    fun linesThatAreNotACardAreIgnored() {
        assertEquals(emptyList<Card>(), cardsToImport("", emptyList()))
        assertEquals(emptyList<Card>(), cardsToImport("no separator\n\n ;A\nQ; \n;", emptyList()))
    }

    @Test
    fun questionsAlreadyInTheListAreIgnored_whateverTheCase() {
        val existing = listOf(Card(1, "Été", "Summer"))

        assertEquals(listOf(Card(question = "Hiver", answer = "Winter")), cardsToImport("ÉTÉ;x\nHiver;Winter", existing))
    }

    @Test
    fun questionsEarlierInTheTextAreIgnored_whateverTheCase() {
        assertEquals(listOf(Card(question = "Q", answer = "first")), cardsToImport("Q;first\n q ;second", emptyList()))
    }

    @Test
    fun anIgnoredLineDoesNotHideALaterCardWithTheSameQuestion() {
        assertEquals(listOf(Card(question = "Q", answer = "A")), cardsToImport("Q;\nQ;A", emptyList()))
    }

    @Test
    fun importedCountLabel_isSingularForOneCardOnly() {
        assertEquals("0 cards imported", importedCountLabel(0))
        assertEquals("1 card imported", importedCountLabel(1))
        assertEquals("2 cards imported", importedCountLabel(2))
    }
}
