package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class CardImportTest {

    private fun import(text: String, vararg existingQuestions: String) =
        cardsToImport(text, existingQuestions.toList())

    @Test
    fun eachLineIsACardInTheOrderOfTheText() {
        val expected = listOf(CardDraft("Zebra", "stripes"), CardDraft("Apple", "fruit"))

        assertEquals(expected, import("Zebra;stripes\nApple;fruit"))
        assertEquals(expected, import("Zebra;stripes\r\nApple;fruit\r\n"))
    }

    @Test
    fun answerIsAllThatFollowsTheFirstSemicolon() {
        assertEquals(listOf(CardDraft("Vowels", "a; e; i")), import("Vowels;a; e; i"))
    }

    @Test
    fun textsAreKeptWithoutLeadingAndTrailingSpaces() {
        assertEquals(listOf(CardDraft("Zebra", "black stripes")), import("  Zebra ;  black stripes "))
    }

    @Test
    fun linesWithoutSemicolonOrWithBlankTextAreIgnored() {
        assertEquals(
            listOf(CardDraft("Apple", "fruit")),
            import("My cards\n\n ;stripes\nZebra; \n;\nApple;fruit"),
        )
    }

    @Test
    fun questionsAlreadyInTheListAreIgnoredWhateverTheCase() {
        assertEquals(
            listOf(CardDraft("Apple", "fruit")),
            import("ZEBRA;stripes\nÉtÉ ;summer\nApple;fruit", "Zebra", "été"),
        )
    }

    @Test
    fun questionsEarlierInTheTextAreIgnoredWhateverTheCase() {
        assertEquals(listOf(CardDraft("Zebra", "stripes")), import("Zebra;stripes\nzebra;animal"))
    }

    @Test
    fun ignoredLineDoesNotHideALaterCard() {
        assertEquals(listOf(CardDraft("Zebra", "stripes")), import("Zebra;\nZebra;stripes"))
    }

    @Test
    fun importCountIsSingularForOneCardOnly() {
        assertEquals("0 cards imported", importCountText(0))
        assertEquals("1 card imported", importCountText(1))
        assertEquals("2 cards imported", importCountText(2))
    }
}
