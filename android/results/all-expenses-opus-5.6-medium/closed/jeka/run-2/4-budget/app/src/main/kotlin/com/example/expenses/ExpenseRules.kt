package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once validated. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

/** Returns the expense described by the two fields, or `null` if one of them is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return ExpenseInput(trimmedLabel, parsedAmount)
}

fun total(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }

val BUDGET: BigDecimal = BigDecimal(100)

/**
 * Tells if the total goes over the budget when it changes from [before] to [after].
 * It is `false` when it was already over: the user has been warned, and is again only once it came back.
 */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean = before <= BUDGET && after > BUDGET
