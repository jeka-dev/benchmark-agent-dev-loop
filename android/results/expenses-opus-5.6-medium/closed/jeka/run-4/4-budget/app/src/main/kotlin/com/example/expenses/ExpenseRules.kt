package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** The label without its leading and trailing spaces, or null when it is blank. */
fun parseLabel(input: String): String? = input.trim().ifEmpty { null }

/** The expense to add, or null when the label or the amount is not valid. */
fun parseExpense(label: String, amount: String): Expense? {
    return Expense(
        label = parseLabel(label) ?: return null,
        amount = parseAmount(amount) ?: return null,
    )
}

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { total, expense -> total + expense.amount }

val BUDGET = BigDecimal(100)

/** Whether an expense, which changes the total from [before] to [after], is the one that goes over the budget. */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean =
    before <= BUDGET && after > BUDGET
