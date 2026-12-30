package com.example.flashcards

import android.app.Application
import android.os.Bundle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CardsViewModel(application: Application, savedState: SavedStateHandle) : AndroidViewModel(application) {
    private val dao = (application as FlashcardsApplication).database.cardDao()

    val cards: StateFlow<List<Card>> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _review = MutableStateFlow<Review?>(null)

    /** The review in progress, or null when the list is shown. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last import added, or null once the user has done something else. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    /** The review to restore after Android stopped the application, until its cards are read. */
    private var reviewToRestore: Bundle? = savedState["review"]

    init {
        savedState.setSavedStateProvider("review") { _review.value?.toBundle() ?: reviewToRestore ?: Bundle() }
        if (reviewToRestore != null) viewModelScope.launch { restoreReview() }
    }

    private suspend fun restoreReview() {
        val allCards = dao.observeAll().first()
        // Null when the user, or a shared text, was faster.
        val saved = reviewToRestore ?: return
        reviewToRestore = null
        _review.value = saved.toReview(allCards)
    }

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
        reviewToRestore = null
        _review.value = review
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.known() }

    fun markAgain() = _review.update { it?.again() }

    fun closeReview() {
        reviewToRestore = null
        _review.value = null
    }
}
