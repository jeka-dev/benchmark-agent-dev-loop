package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once validated. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns the expense to add, or null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim().ifEmpty { return null }
    return parseAmount(amount)?.let { NewExpense(trimmed, it) }
}

fun total(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }

val BUDGET = BigDecimal("100.00")

/**
 * Tells if an expense, which changes the total from [before] to [after], makes it go over the budget.
 * It is false when the total was already over it, so the user is warned once, until the total comes back.
 */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean = before <= BUDGET && after > BUDGET
