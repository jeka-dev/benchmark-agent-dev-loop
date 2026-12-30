package com.example.flashcards

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashcardsViewModelTest {

    private val store = InMemoryCardStore()
    private val viewModel = FlashcardsViewModel(store)

    @Test
    fun startsEmpty() {
        assertEquals(emptyList<Card>(), viewModel.cards)
    }

    @Test
    fun keepsCardsInTheOrderTheyWereAdded() {
        assertTrue(viewModel.add("b", "1"))
        assertTrue(viewModel.add("a", "2"))

        assertEquals(listOf("b" to "1", "a" to "2"), viewModel.contents())
    }

    @Test
    fun trimsQuestionAndAnswer() {
        viewModel.add("  Capital of France? ", " Paris  ")

        assertEquals(listOf("Capital of France?" to "Paris"), viewModel.contents())
    }

    @Test
    fun refusesBlankQuestionOrAnswer() {
        assertFalse(viewModel.add("", "answer"))
        assertFalse(viewModel.add("   ", "answer"))
        assertFalse(viewModel.add("question", ""))
        assertFalse(viewModel.add("question", "   "))

        assertEquals(emptyList<Card>(), viewModel.cards)
        assertEquals(emptyList<Card>(), store.load())
    }

    @Test
    fun deletesOnlyTheGivenCardAmongIdenticalOnes() {
        repeat(3) { viewModel.add("question", "answer") }
        val (first, second, third) = viewModel.cards

        viewModel.delete(second)

        assertEquals(listOf(first, third), viewModel.cards)
    }

    @Test
    fun findsTheCardsAgainAfterARestart() {
        viewModel.add("a", "1")
        viewModel.add("b", "2")
        viewModel.add("c", "3")
        viewModel.delete(viewModel.cards[1])

        assertEquals(viewModel.cards, FlashcardsViewModel(store).cards)
        assertEquals(listOf("a" to "1", "c" to "3"), viewModel.contents())
    }

    @Test
    fun countsCards() {
        assertEquals("0 cards", cardCountLabel(0))
        assertEquals("1 card", cardCountLabel(1))
        assertEquals("2 cards", cardCountLabel(2))
    }

    @Test
    fun startsNoReviewWithoutCards() {
        viewModel.startReview()

        assertNull(viewModel.review)
    }

    @Test
    fun reviewsFromTheFirstCardEachTime() {
        viewModel.add("a", "1")
        viewModel.add("b", "2")
        viewModel.startReview()
        viewModel.showAnswer()
        viewModel.markAgain()
        assertEquals("b", viewModel.review?.card?.question)

        viewModel.closeReview()
        assertNull(viewModel.review)

        viewModel.startReview()
        assertEquals(Review(viewModel.cards), viewModel.review)
        assertEquals("a", viewModel.review?.card?.question)
    }

    private fun FlashcardsViewModel.contents() = cards.map { it.question to it.answer }
}

private class InMemoryCardStore : CardStore {
    private val cards = mutableListOf<Card>()
    private var lastId = 0L

    override fun load(): List<Card> = cards.toList()

    override fun insert(question: String, answer: String) =
        Card(++lastId, question, answer).also { cards += it }

    override fun delete(id: Long) {
        cards.removeAll { it.id == id }
    }

    override fun close() = Unit
}
