package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExpensesViewModel(private val app: ExpensesApp) : ViewModel() {
    private val dao = app.database.expenses()

    val expenses: StateFlow<List<Expense>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns false, and adds nothing, if the label or the amount is not valid. */
    fun add(label: String, amount: String): Boolean {
        val input = parseExpense(label, amount) ?: return false
        app.writeScope.launch {
            dao.insertAndCheckBudget(Expense(input.label, input.amount))?.let { notifyBudgetExceeded(app, it) }
        }
        return true
    }

    fun delete(expense: Expense) {
        app.writeScope.launch { dao.delete(expense.id) }
    }
}
