package com.example.expenses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import java.math.BigDecimal

/**
 * Each change is a single small row, written before it is shown: what is on the screen is always
 * saved, even when the process is killed right after.
 */
class ExpensesViewModel(private val store: ExpenseStore) : ViewModel() {

    /** The newest first. */
    var expenses: List<Expense> by mutableStateOf(store.load())
        private set

    val total: BigDecimal
        get() = totalOf(expenses)

    /** Adds the expense and returns true, or does nothing and returns false when it is not valid. */
    fun add(label: String, amount: String): Boolean {
        val expense = parseExpense(label, amount) ?: return false
        expenses = listOf(store.add(expense)) + expenses
        return true
    }

    fun delete(id: Long) {
        store.delete(id)
        expenses = expenses.filterNot { it.id == id }
    }
}
