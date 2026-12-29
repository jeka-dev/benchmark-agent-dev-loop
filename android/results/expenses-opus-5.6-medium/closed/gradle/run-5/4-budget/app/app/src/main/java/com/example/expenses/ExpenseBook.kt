package com.example.expenses

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.core.parseAmount
import java.io.IOException
import java.math.BigDecimal

/**
 * The expenses, the newest first. Each change is saved before it is visible.
 * [onBudgetExceeded] is called when an expense makes the total go over the budget.
 */
class ExpenseBook(
    private val store: ExpenseStore,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit = {},
) {

    var expenses: List<Expense> by mutableStateOf(store.load())
        private set

    private var nextId = (expenses.maxOfOrNull { it.id } ?: 0) + 1

    /** Adds an expense. Returns false, and changes nothing, when the input is not valid. */
    @Throws(IOException::class)
    fun add(label: String, amount: String): Boolean {
        val trimmed = label.trim()
        val parsed = parseAmount(amount)
        if (trimmed.isEmpty() || parsed == null) return false
        val before = expenses.total()
        update(listOf(Expense(nextId, trimmed, parsed)) + expenses)
        nextId++
        val after = expenses.total()
        if (goesOverBudget(before, after)) onBudgetExceeded(after)
        return true
    }

    @Throws(IOException::class)
    fun delete(id: Long) = update(expenses.filterNot { it.id == id })

    private fun update(changed: List<Expense>) {
        store.save(changed)
        expenses = changed
    }
}
