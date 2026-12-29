package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExpensesViewModel(private val app: ExpensesApplication) : ViewModel() {
    private val dao = app.database.expenses()

    /** Null until the expenses are loaded. */
    val expenses: StateFlow<List<Expense>?> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns false, and adds nothing, if the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val new = parseExpense(label, amount) ?: return false
        app.writeScope.launch {
            dao.addCheckingBudget(Expense(label = new.label, amount = new.amount))?.let(app::notifyBudgetExceeded)
        }
        return true
    }

    fun delete(expense: Expense) {
        app.writeScope.launch { dao.delete(expense.id) }
    }
}
