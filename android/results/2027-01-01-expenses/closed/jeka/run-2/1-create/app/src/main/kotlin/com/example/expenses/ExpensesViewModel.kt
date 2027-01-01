package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExpensesViewModel(private val dao: ExpenseDao) : ViewModel() {

    /** The newest first. */
    val expenses: StateFlow<List<Expense>> =
        dao.observeNewestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Adds the expense and returns `true`, or does nothing and returns `false` if the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val expense = parseExpense(label, amount) ?: return false
        write { dao.insert(expense) }
        return true
    }

    fun delete(expense: Expense) = write { dao.delete(expense.id) }

    /** Started at once and not cancellable: leaving the screen right after an action must not lose it. */
    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch(start = CoroutineStart.UNDISPATCHED) {
            withContext(NonCancellable) { action() }
        }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ExpensesViewModel((this[APPLICATION_KEY] as ExpensesApplication).database.expenseDao())
            }
        }
    }
}
