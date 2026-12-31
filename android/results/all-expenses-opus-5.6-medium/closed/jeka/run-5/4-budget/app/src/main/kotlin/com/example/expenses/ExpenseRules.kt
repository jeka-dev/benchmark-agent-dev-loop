package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once validated. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns the expense to add, or null when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    return NewExpense(trimmedLabel, parseAmount(amount) ?: return null)
}

fun totalOf(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal.ZERO, BigDecimal::add)

val BUDGET = BigDecimal("100.00")

/**
 * Whether an expense that changes the total from [before] to [after] makes it go over the budget.
 * It is false when the total was already over: only the first expense over the budget is worth a warning.
 */
fun exceedsBudget(before: BigDecimal, after: BigDecimal): Boolean = before <= BUDGET && after > BUDGET
