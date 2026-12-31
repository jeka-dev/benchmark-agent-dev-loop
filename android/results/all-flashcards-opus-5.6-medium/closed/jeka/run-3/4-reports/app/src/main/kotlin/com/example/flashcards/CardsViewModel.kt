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

    /** `null` until the cards are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _review = MutableStateFlow<Review?>(null)

    /** `null` when no review is in progress. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last import added, or `null` once the user did something else. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    /** Returns `false`, without adding anything, when the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        _importedCount.value = null
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    /** Goes back to the list, which shows the result. */
    fun importText(text: String) {
        closeReview()
        viewModelScope.launch { _importedCount.value = dao.importText(text) }
    }

    fun delete(card: Card) {
        _importedCount.value = null
        viewModelScope.launch { dao.delete(card.id) }
    }

    fun startReview() {
        _importedCount.value = null
        _review.value = newReview(cards.value.orEmpty())
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.known() }

    fun markAgain() = _review.update { it?.again() }

    fun closeReview() {
        _review.value = null
    }
}
