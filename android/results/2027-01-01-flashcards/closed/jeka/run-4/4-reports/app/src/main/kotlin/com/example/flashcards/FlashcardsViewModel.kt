package com.example.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FlashcardsViewModel(private val dao: FlashcardDao) : ViewModel() {

    /** `null` until the cards are loaded. */
    val cards: StateFlow<List<Flashcard>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _review = MutableStateFlow<Review?>(null)

    /** `null` when no review is open. */
    val review: StateFlow<Review?> = _review.asStateFlow()

    private val _importMessage = MutableStateFlow<String?>(null)

    /** The result of the last import, until the user does something else. */
    val importMessage: StateFlow<String?> = _importMessage.asStateFlow()

    /** Adds the cards of a shared text, and returns to the list to show how many. */
    fun importText(text: String) {
        closeReview()
        write { _importMessage.value = importedText(dao.importText(text)) }
    }

    /** Does nothing when there is no card. */
    fun startReview() {
        val started = reviewOf(cards.value.orEmpty()) ?: return
        _importMessage.value = null
        _review.value = started
    }

    fun updateReview(review: Review) {
        _review.value = review
    }

    fun closeReview() {
        _review.value = null
    }

    /** Returns `false`, and adds nothing, if one of the texts is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = flashcardOf(question, answer) ?: return false
        _importMessage.value = null
        write { dao.insert(card) }
        return true
    }

    fun delete(card: Flashcard) {
        _importMessage.value = null
        write { dao.delete(card.id) }
    }

    /** What the user did is saved even if they leave the screen right after. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }
}
