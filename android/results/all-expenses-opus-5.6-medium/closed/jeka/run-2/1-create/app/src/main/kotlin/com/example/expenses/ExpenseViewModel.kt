package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExpenseViewModel(private val dao: ExpenseDao) : ViewModel() {

    val expenses: StateFlow<List<Expense>> = dao.newestFirst()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns `false`, without adding anything, if the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val input = parseExpense(label, amount) ?: return false
        viewModelScope.launch { dao.insert(Expense(label = input.label, amount = input.amount)) }
        return true
    }

    fun delete(expense: Expense) {
        viewModelScope.launch { dao.delete(expense.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                ExpenseViewModel(ExpenseDatabase.get(checkNotNull(this[APPLICATION_KEY])).expenseDao())
            }
        }
    }
}
