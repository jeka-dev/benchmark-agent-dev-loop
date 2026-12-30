package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExpensesViewModel(private val dao: ExpenseDao) : ViewModel() {

    /** The newest first. */
    val expenses: StateFlow<List<Expense>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns false, and does nothing, when the label or the amount is not valid. */
    fun add(label: String, amount: String): Boolean {
        val expense = parseExpense(label, amount) ?: return false
        viewModelScope.launch { dao.insert(Expense(label = expense.label, amount = expense.amount)) }
        return true
    }

    fun delete(expense: Expense) {
        viewModelScope.launch { dao.delete(expense.id) }
    }
}
