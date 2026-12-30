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

    @Test
    fun importsCardsAtTheEndOfTheList() {
        viewModel.add("b", "1")

        viewModel.importCards("c;2\nB;3\na;4")

        assertEquals(listOf("b" to "1", "c" to "2", "a" to "4"), viewModel.contents())
        assertEquals(2, viewModel.importedCount)
        assertEquals(viewModel.cards, store.load())
    }

    @Test
    fun importsNothingFromTheSameTextTwice() {
        viewModel.importCards("a;1")
        viewModel.importCards("a;1")

        assertEquals(listOf("a" to "1"), viewModel.contents())
        assertEquals(0, viewModel.importedCount)
    }

    @Test
    fun returnsToTheListWhenCardsAreImportedDuringAReview() {
        viewModel.add("a", "1")
        viewModel.startReview()

        viewModel.importCards("b;2")

        assertNull(viewModel.review)
        assertEquals(1, viewModel.importedCount)
    }

    @Test
    fun forgetsTheImportedCountAtTheNextAction() {
        val actions = listOf<() -> Unit>(
            { viewModel.add("new", "1") },
            { viewModel.delete(viewModel.cards.first()) },
            { viewModel.startReview() },
        )
        for (action in actions) {
            viewModel.importCards("a;1\nb;2")
            action()
            assertNull(viewModel.importedCount)
        }
    }

    private fun FlashcardsViewModel.contents() = cards.map { it.question to it.answer }
}

private class InMemoryCardStore : CardStore {
    private val cards = mutableListOf<Card>()
    private var lastId = 0L

    override fun load(): List<Card> = cards.toList()

    override fun insert(drafts: List<CardDraft>) =
        drafts.map { Card(++lastId, it.question, it.answer) }.also { cards += it }

    override fun delete(id: Long) {
        cards.removeAll { it.id == id }
    }

    override fun close() = Unit
}
