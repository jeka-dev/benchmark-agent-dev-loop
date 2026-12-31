package com.example.expenses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import java.math.BigDecimal

/** [onBudgetExceeded] receives the total, when an expense makes it go over the budget. */
class ExpensesViewModel(
    private val store: ExpenseStore,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit,
) : ViewModel() {

    var expenses by mutableStateOf(store.load())
        private set

    /** Returns false, and does nothing, when the label or the amount is not valid. */
    fun add(label: String, amount: String): Boolean {
        val before = expenses
        update(before.plusExpense(label, amount) ?: return false)
        if (goesOverBudget(before, expenses)) onBudgetExceeded(expenses.total())
        return true
    }

    fun delete(id: Long) = update(expenses.minusExpense(id))

    private fun update(changed: List<Expense>) {
        store.save(changed)
        expenses = changed
    }
}
