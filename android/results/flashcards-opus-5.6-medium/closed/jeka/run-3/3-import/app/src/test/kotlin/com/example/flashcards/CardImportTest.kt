package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun parse(text: String, vararg existing: String) =
        parseSharedCards(text, existing.toList()).map { it.question to it.answer }

    @Test
    fun eachLineIsACardInTheOrderOfTheText() {
        assertEquals(listOf("Zebra" to "1", "Apple" to "2", "Mango" to "3"), parse("Zebra;1\nApple;2\r\nMango;3\n"))
    }

    @Test
    fun surroundingSpacesAreRemoved() {
        assertEquals(listOf("Capital of France?" to "The city of Paris"), parse("  Capital of France? ;  The city of Paris "))
    }

    @Test
    fun onlyFirstSemicolonSeparates() {
        assertEquals(listOf("Colors" to "red; green;blue"), parse("Colors;red; green;blue"))
    }

    @Test
    fun linesThatAreNotCardsAreIgnored() {
        assertEquals(listOf("Q" to "A"), parse("My cards\n\n;\n ;answer\nquestion; \nQ;A"))
        assertEquals(emptyList<Pair<String, String>>(), parse(""))
    }

    @Test
    fun questionAlreadyInTheListIsIgnoredWhateverTheCase() {
        assertEquals(listOf("Été" to "Summer"), parse("CAPITAL of france?;Lyon\nÉté;Summer\nhiver;Winter", "Capital of France?", "HIVER"))
    }

    @Test
    fun questionEarlierInTheTextIsIgnoredWhateverTheCase() {
        assertEquals(listOf("Été" to "Summer"), parse("Été;Summer\n ÉTÉ ;Other\nété;Another"))
    }

    @Test
    fun ignoredLineDoesNotHideALaterCard() {
        assertEquals(listOf("Q" to "A"), parse("Q;\nQ;A"))
    }

    @Test
    fun importedLabelIsSingularOnlyForOneCard() {
        assertEquals("0 cards imported", importedLabel(0))
        assertEquals("1 card imported", importedLabel(1))
        assertEquals("2 cards imported", importedLabel(2))
    }
}
