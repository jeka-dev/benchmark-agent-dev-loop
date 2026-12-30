package com.example.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CardsViewModel(private val dao: CardDao) : ViewModel() {

    /** Null until the cards are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.all().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _review = MutableStateFlow<Review?>(null)

    /** Null when the list is on screen. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last import added, until the user does something else. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    /** Returns false, without adding anything, when the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        _importedCount.value = null
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        _importedCount.value = null
        viewModelScope.launch { dao.delete(card) }
    }

    /** Adds the cards of a shared text, and shows the list. */
    fun importCards(text: String) {
        closeReview()
        _importedCount.value = null
        viewModelScope.launch { _importedCount.value = dao.importCards(text) }
    }

    /** Does nothing when there is no card. */
    fun startReview() {
        val review = newReview(cards.value.orEmpty()) ?: return
        _importedCount.value = null
        _review.value = review
    }

    fun updateReview(change: Review.() -> Review) = _review.update { it?.change() }

    fun closeReview() {
        _review.value = null
    }
}
