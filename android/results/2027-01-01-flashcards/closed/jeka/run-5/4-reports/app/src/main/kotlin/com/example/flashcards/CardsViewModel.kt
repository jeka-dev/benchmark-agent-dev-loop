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

    private val cardDao = CardDatabase.get(application).cardDao()

    /** `null` until the cards are read from the database. */
    val cards: StateFlow<List<Card>?> = cardDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** The number of cards of the last import, or `null` once the user has done something else. */
    val importedCount: StateFlow<Int?> = _importedCount.asStateFlow()

    private val _review = MutableStateFlow<Review?>(null)

    /** The review in progress or just finished, or `null` when the list is shown. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    /** Returns `false`, without adding anything, when one of the texts is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = newCardOrNull(question, answer) ?: return false
        _importedCount.value = null
        viewModelScope.launch { cardDao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        _importedCount.value = null
        viewModelScope.launch { cardDao.delete(card.id) }
    }

    /** Adds the cards of a shared text, and goes back to the list, which shows how many. */
    fun importText(text: String) {
        closeReview()
        _importedCount.value = null
        viewModelScope.launch {
            // Leaving the application at once must not lose the shared cards
            _importedCount.value = withContext(NonCancellable) { cardDao.importText(text) }
        }
    }

    /** Does nothing when there is no card. */
    fun startReview() {
        val newReview = newReviewOrNull(cards.value.orEmpty()) ?: return
        _importedCount.value = null
        _review.value = newReview
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.markKnown() }

    fun markAgain() = _review.update { it?.markAgain() }

    fun closeReview() {
        _review.value = null
    }
}
