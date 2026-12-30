package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class DeckTest {

    private val Deck.questions get() = cards.map { it.question }

    @Test
    fun cardsKeepTheOrderTheyWereAddedIn() {
        val deck = Deck().add("b", "1").add("a", "2").add("c", "3")

        assertEquals(listOf("b", "a", "c"), deck.questions)
        assertEquals(listOf("1", "2", "3"), deck.cards.map { it.answer })
    }

    @Test
    fun textsAreTrimmed() {
        val card = Deck().add("  What is it? ", " A  card  ").cards.single()

        assertEquals("What is it?", card.question)
        assertEquals("A  card", card.answer)
    }

    @Test
    fun blankTextsAddNothing() {
        val deck = Deck().add("question", "answer")

        assertEquals(deck, deck.add("", "answer"))
        assertEquals(deck, deck.add("   ", "answer"))
        assertEquals(deck, deck.add("question", ""))
        assertEquals(deck, deck.add("question", "   "))
    }

    @Test
    fun deleteRemovesOnlyThatCard() {
        val deck = Deck().add("same", "1").add("same", "2").add("other", "3")

        val remaining = deck.delete(deck.cards[0].id)

        assertEquals(listOf("2", "3"), remaining.cards.map { it.answer })
    }

    @Test
    fun cardAddedAfterADeletionHasItsOwnId() {
        val deck = Deck().add("a", "1").add("b", "2")

        val changed = deck.delete(deck.cards[0].id).add("c", "3")

        assertEquals(listOf("b", "c"), changed.questions)
        assertEquals(2, changed.cards.distinctBy { it.id }.size)
    }

    @Test
    fun countLabelAgreesWithTheNumberOfCards() {
        val one = Deck().add("a", "1")

        assertEquals("0 cards", Deck().countLabel)
        assertEquals("1 card", one.countLabel)
        assertEquals("2 cards", one.add("b", "2").countLabel)
    }
}
