package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

data class Expense(val id: Long, val label: String, val amount: BigDecimal)

/** What the user typed, once checked: a trimmed label and a positive amount. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** The expense described by the two fields, or null when one of them is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return null
    return parseAmount(amount)?.let { NewExpense(trimmed, it) }
}

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }

val BUDGET: BigDecimal = BigDecimal(100)

/** Whether the total goes over the budget, when it was not over it already. */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean =
    before <= BUDGET && after > BUDGET
