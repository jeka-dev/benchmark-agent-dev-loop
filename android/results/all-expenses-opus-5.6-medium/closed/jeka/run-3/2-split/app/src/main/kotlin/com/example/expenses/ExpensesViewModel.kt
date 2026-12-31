package com.example.expenses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

class ExpensesViewModel(private val store: ExpenseStore) : ViewModel() {

    var expenses by mutableStateOf(store.load())
        private set

    /** Returns false, and does nothing, when the label or the amount is not valid. */
    fun add(label: String, amount: String): Boolean {
        update(expenses.plusExpense(label, amount) ?: return false)
        return true
    }

    fun delete(id: Long) = update(expenses.minusExpense(id))

    private fun update(changed: List<Expense>) {
        store.save(changed)
        expenses = changed
    }
}
