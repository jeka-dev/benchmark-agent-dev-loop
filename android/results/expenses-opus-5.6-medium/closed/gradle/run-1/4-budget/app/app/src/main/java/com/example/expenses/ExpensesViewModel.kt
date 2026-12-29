package com.example.expenses

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.example.core.Money
import com.example.core.sum

/**
 * The expenses on the screen, always the same as the ones in the [store].
 *
 * The store is called synchronously: each call handles a single small row, and an expense
 * that is on the screen is then known to be saved, even if the application is killed right after.
 *
 * [onBudgetExceeded] is called each time an expense makes the total go over the budget.
 */
class ExpensesViewModel(
    private val store: ExpenseStore,
    private val onBudgetExceeded: (total: Money) -> Unit = {},
) : ViewModel() {

    /** The newest first. */
    var expenses by mutableStateOf(store.load())
        private set

    val total by derivedStateOf { expenses.map { it.amount }.sum() }

    /** Adds an expense, and returns true; or does nothing, and returns false, if the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val trimmed = label.trim()
        val money = Money.parse(amount)
        if (trimmed.isEmpty() || money == null) return false
        val before = total
        expenses = listOf(store.insert(trimmed, money)) + expenses
        if (goesOverBudget(before, total)) onBudgetExceeded(total)
        return true
    }

    fun delete(id: Long) {
        store.delete(id)
        expenses = expenses.filterNot { it.id == id }
    }
}
