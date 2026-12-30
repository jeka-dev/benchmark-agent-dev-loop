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
    private val dao = CardDatabase.get(application).cardDao()

    /** Null until the cards are read from the database. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _review = MutableStateFlow<Review?>(null)

    /** Null when the list is on screen. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    fun add(card: Card) {
        viewModelScope.launch { dao.insert(card) }
    }

    fun delete(card: Card) {
        viewModelScope.launch { dao.delete(card.id) }
    }

    fun startReview() {
        _review.value = newReview(cards.value.orEmpty())
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.markKnown() }

    fun markAgain() = _review.update { it?.markAgain() }

    fun closeReview() {
        _review.value = null
    }
}
