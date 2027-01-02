package com.example.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _importedCount = MutableStateFlow<Int?>(null)

    /** How many cards the last import added, or null once the user has done something else. */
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
        viewModelScope.launch { dao.delete(card) }
    }

    /** Adds the cards of a text shared by another application, and shows the list. */
    fun importText(text: String) {
        closeReview()
        _importedCount.value = null
        viewModelScope.launch { _importedCount.value = dao.importText(text) }
    }

    private val _review = MutableStateFlow<Review?>(null)

    /** Null when the list is shown. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    /** Does nothing when there is no card. */
    fun startReview() {
        _importedCount.value = null
        _review.value = startReview(cards.value.orEmpty())
    }

    fun showAnswer() = _review.update { it?.showAnswer() }

    fun markKnown() = _review.update { it?.markKnown() }

    fun markAgain() = _review.update { it?.markAgain() }

    fun closeReview() {
        _review.value = null
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as FlashcardsApplication
                CardsViewModel(application.database.cardDao())
            }
        }
    }
}
