package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeckTest {

    private val store = InMemoryCardStore()
    private val deck = Deck(store)

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<Card>(), deck.cards)
    }

    @Test
    fun `keeps the cards in the order they were added`() {
        assertTrue(deck.add("b", "1"))
        assertTrue(deck.add("a", "2"))

        assertEquals(listOf("b" to "1", "a" to "2"), deck.cards.map { it.question to it.answer })
    }

    @Test
    fun `trims both sides`() {
        deck.add("  Capital of France? ", " Paris  ")

        val card = deck.cards.single()
        assertEquals("Capital of France?", card.question)
        assertEquals("Paris", card.answer)
    }

    @Test
    fun `refuses a card with a blank side`() {
        assertFalse(deck.add("", "answer"))
        assertFalse(deck.add("   ", "answer"))
        assertFalse(deck.add("question", ""))
        assertFalse(deck.add("question", "   "))

        assertEquals(emptyList<Card>(), deck.cards)
        assertEquals(emptyList<Card>(), store.load())
    }

    @Test
    fun `deletes only the given card, even among identical ones`() {
        repeat(3) { deck.add("same", "same") }
        val (first, second, third) = deck.cards

        deck.delete(second.id)

        assertEquals(listOf(first, third), deck.cards)
    }

    @Test
    fun `finds the cards again when restarted`() {
        deck.add("kept", "1")
        deck.add("deleted", "2")
        deck.delete(deck.cards.last().id)

        assertEquals(listOf("kept"), Deck(store).cards.map { it.question })
    }

    @Test
    fun `counts the cards`() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }
}

class InMemoryCardStore : CardStore {
    private val cards = mutableListOf<Card>()
    private var nextId = 1L

    override fun load() = cards.toList()

    override fun insert(newCards: List<NewCard>) =
        newCards.map { Card(nextId++, it.question, it.answer) }.also { cards += it }

    override fun delete(id: Long) {
        cards.removeAll { it.id == id }
    }
}
