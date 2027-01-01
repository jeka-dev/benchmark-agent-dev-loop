package com.example.flashcards

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class CardsViewModel(application: Application) : AndroidViewModel(application) {

    private val dao = CardDatabase.get(application).cardDao()

    /** The cards in the order they were added, or null until they are loaded. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _review = MutableStateFlow<Review?>(null)

    /** The review in progress, or null when the list is shown. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    private val _pausedReview = MutableStateFlow<Review?>(null)

    /** The review that an import interrupted to show the list, if any. */
    val pausedReview: StateFlow<Review?> = _pausedReview.asStateFlow()

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last import added, or null if the user did something else since. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    /** Returns false, without adding anything, if the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCard(question, answer) ?: return false
        _importedCount.value = null
        write { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        _importedCount.value = null
        write { dao.delete(card) }
    }

    /** Adds the cards of a text shared by another application, and shows the list. */
    fun importText(text: String) {
        _review.value?.let { _pausedReview.value = it }
        _review.value = null
        _importedCount.value = null
        write { _importedCount.value = dao.importText(text) }
    }

    fun resumeReview() {
        _importedCount.value = null
        _review.value = _pausedReview.value
        _pausedReview.value = null
    }

    /** Does nothing when there is no card. */
    fun startReview() {
        _importedCount.value = null
        val review = newReview(cards.value.orEmpty()) ?: return
        _pausedReview.value = null
        _review.value = review
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.markKnown() }

    fun markAgain() = _review.update { it?.markAgain() }

    fun closeReview() {
        _review.value = null
    }

    /** Completes the change even if the user leaves the screen just after asking for it. */
    private fun write(change: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { change() } }
    }
}
