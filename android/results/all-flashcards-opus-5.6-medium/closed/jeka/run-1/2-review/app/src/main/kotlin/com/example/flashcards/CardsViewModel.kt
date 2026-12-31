package com.example.flashcards

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CardsViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = (application as FlashcardsApplication).database.cardDao()

    /** The cards in the order they were added, or `null` until they are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _review = MutableStateFlow<Review?>(null)

    /** The review in progress, or `null` when the list is shown. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    /** Returns `false`, without adding anything, if the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        viewModelScope.launch { dao.delete(card.id) }
    }

    /** Does nothing if there is no card. */
    fun startReview() {
        _review.value = startReview(cards.value.orEmpty())
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.markKnown() }

    fun markAgain() = _review.update { it?.markAgain() }

    fun closeReview() {
        _review.value = null
    }
}
