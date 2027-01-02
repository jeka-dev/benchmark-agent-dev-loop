package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once validated. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

/** Returns null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmed = label.trim().ifEmpty { return null }
    return ExpenseInput(trimmed, parseAmount(amount) ?: return null)
}

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }

val BUDGET: BigDecimal = BigDecimal(100)

/** The total before and after an expense was added. */
data class TotalChange(val before: BigDecimal, val after: BigDecimal) {

    /** False if the total was already over the budget: the user is warned once, until it comes back within it. */
    val goesOverBudget: Boolean
        get() = before <= BUDGET && after > BUDGET
}
