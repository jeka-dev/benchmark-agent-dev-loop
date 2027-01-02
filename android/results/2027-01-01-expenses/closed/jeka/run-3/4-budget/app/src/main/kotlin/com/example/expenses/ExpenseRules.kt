package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once checked. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

/** The expense to add, or null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmed = label.trim().ifEmpty { return null }
    return parseAmount(amount)?.let { ExpenseInput(trimmed, it) }
}

fun total(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal.ZERO, BigDecimal::add)

val BUDGET = BigDecimal("100")

/**
 * Whether the total has just gone over the budget. When it was over it already, the user has been told: it must come
 * back to the budget or less before the next warning.
 */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean = before <= BUDGET && after > BUDGET
