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

    /** Null until the cards are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _review = MutableStateFlow<Review?>(null)

    /** The review in progress, or null when the list is on screen. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last shared text added, or null once the user did something else. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    /** Returns false, and adds nothing, if the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        _importedCount.value = null
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        _importedCount.value = null
        viewModelScope.launch { dao.delete(card.id) }
    }

    /** Adds the cards of a text shared by another application, and goes to the list. */
    fun importText(text: String) {
        _review.value = null
        _importedCount.value = null
        viewModelScope.launch { _importedCount.value = dao.importText(text) }
    }

    /** Does nothing if there is no card. */
    fun startReview() {
        _review.value = newReview(cards.value.orEmpty()) ?: return
        _importedCount.value = null
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.markKnown() }

    fun markAgain() = _review.update { it?.markAgain() }

    fun leaveReview() {
        _review.value = null
    }
}
