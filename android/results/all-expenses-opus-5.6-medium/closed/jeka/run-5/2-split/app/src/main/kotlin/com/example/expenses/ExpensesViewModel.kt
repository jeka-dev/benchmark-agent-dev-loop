package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

class ExpensesViewModel(private val repository: ExpenseRepository) : ViewModel() {

    /** The newest first. Null until they are loaded. */
    val expenses: StateFlow<List<Expense>?> =
        repository.expenses.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns false, and does nothing, when the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val expense = parseExpense(label, amount) ?: return false
        repository.add(expense)
        return true
    }

    fun delete(expense: Expense) {
        repository.delete(expense)
    }

    companion object {
        val Factory = viewModelFactory {
            initializer { ExpensesViewModel((this[APPLICATION_KEY] as ExpensesApplication).repository) }
        }
    }
}
