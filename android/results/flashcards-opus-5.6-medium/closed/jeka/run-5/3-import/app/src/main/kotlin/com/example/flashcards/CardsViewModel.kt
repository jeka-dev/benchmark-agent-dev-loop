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

    val cards: StateFlow<List<Card>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _review = MutableStateFlow<Review?>(null)

    /** The review in progress, or null when the list is shown. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last import added, or null once the user has done something else. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    /** Returns false, and adds nothing, when the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = createCard(question, answer) ?: return false
        _importedCount.value = null
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        _importedCount.value = null
        viewModelScope.launch { dao.delete(card) }
    }

    /** Adds the cards of a text shared by another application, and goes back to the list to show how many. */
    fun importText(text: String) {
        closeReview()
        _importedCount.value = null
        viewModelScope.launch { _importedCount.value = dao.importText(text) }
    }

    fun openReview() {
        val review = startReview(cards.value) ?: return
        _importedCount.value = null
        _review.value = review
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.known() }

    fun markAgain() = _review.update { it?.again() }

    fun closeReview() {
        _review.value = null
    }
}
