package com.example.flashcards

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Not a data class: two imports of the same number of cards are different. */
class ImportResult(val count: Int)

class CardsViewModel(private val dao: CardDao) : ViewModel() {

    /** Null until the cards are read from the database. */
    val cards: StateFlow<List<Card>?> =
        dao.observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _lastImport = MutableStateFlow<ImportResult?>(null)

    /** The import to tell the user about, until they do something else. */
    val lastImport: StateFlow<ImportResult?> = _lastImport.asStateFlow()

    /** Returns false, without adding anything, when the question or the answer is blank. */
    fun add(question: String, answer: String): Boolean {
        val card = createCard(question, answer) ?: return false
        dismissImport()
        viewModelScope.launch { dao.insert(card) }
        return true
    }

    fun delete(card: Card) {
        dismissImport()
        viewModelScope.launch { dao.delete(card.id) }
    }

    fun importText(text: String) {
        viewModelScope.launch { _lastImport.value = ImportResult(dao.importText(text)) }
    }

    fun dismissImport() {
        _lastImport.value = null
    }
}
