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

    private val cardDao = CardDatabase.get(application).cardDao()

    /** `null` until the cards are read from the database. */
    val cards: StateFlow<List<Card>?> = cardDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns `false`, without adding anything, when one of the texts is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCardOrNull(question, answer) ?: return false
        viewModelScope.launch { cardDao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        viewModelScope.launch { cardDao.delete(card.id) }
    }

    private val _review = MutableStateFlow<Review?>(null)

    /** The review in progress or just finished, or `null` when the list is shown. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    /** Does nothing when there is no card. */
    fun startReview() {
        _review.value = newReviewOrNull(cards.value.orEmpty())
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.markKnown() }

    fun markAgain() = _review.update { it?.markAgain() }

    fun closeReview() {
        _review.value = null
    }
}
