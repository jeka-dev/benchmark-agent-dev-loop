package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Test

class DeckTest {

    private val deck = Deck().add("Q1", "A1").add("Q2", "A2").add("Q3", "A3")

    private fun Deck.questions() = cards.map { it.question }

    @Test
    fun isEmptyAtFirst() {
        assertEquals(emptyList<Card>(), Deck().cards)
    }

    @Test
    fun keepsTheCardsInTheOrderTheyWereAdded() {
        assertEquals(listOf("Q1", "Q2", "Q3"), deck.questions())
        assertEquals(listOf("A1", "A2", "A3"), deck.cards.map { it.answer })
    }

    @Test
    fun removesLeadingAndTrailingSpaces() {
        val card = Deck().add("  the question ", " the answer  ").cards.single()

        assertEquals("the question", card.question)
        assertEquals("the answer", card.answer)
    }

    @Test
    fun ignoresACardWithABlankText() {
        assertEquals(deck, deck.add("", "answer"))
        assertEquals(deck, deck.add("  ", "answer"))
        assertEquals(deck, deck.add("question", ""))
        assertEquals(deck, deck.add("question", "  "))
    }

    @Test
    fun deletesOnlyTheGivenCard() {
        assertEquals(listOf("Q1", "Q3"), deck.delete(deck.cards[1].id).questions())
    }

    @Test
    fun deletesOnlyOneOfTwoIdenticalCards() {
        val twins = Deck().add("Q", "A").add("Q", "A")

        assertEquals(listOf(twins.cards[1]), twins.delete(twins.cards[0].id).cards)
    }

    @Test
    fun addsAtTheEndAfterADeletion() {
        val updated = deck.delete(deck.cards[0].id).add("Q4", "A4")

        assertEquals(listOf("Q2", "Q3", "Q4"), updated.questions())
        assertEquals(updated.cards.sortedBy { it.id }, updated.cards)
        assertEquals(3, updated.cards.distinctBy { it.id }.size)
    }

    @Test
    fun countsTheCards() {
        assertEquals("0 cards", Deck().countLabel)
        assertEquals("1 card", Deck().add("Q", "A").countLabel)
        assertEquals("2 cards", Deck().add("Q", "A").add("Q", "A").countLabel)
    }
}
