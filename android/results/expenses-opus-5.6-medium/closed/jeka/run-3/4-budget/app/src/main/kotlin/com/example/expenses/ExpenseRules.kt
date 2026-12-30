package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user asks to add, once validated. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns the expense described by the content of the two fields, or null if it is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return NewExpense(trimmedLabel, parsedAmount)
}

fun total(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal.ZERO, BigDecimal::add)

val BUDGET: BigDecimal = BigDecimal(100)

/** Whether the total has just gone over the budget. It is false when it was already over it. */
fun goesOverBudget(totalBefore: BigDecimal, totalAfter: BigDecimal): Boolean =
    totalBefore <= BUDGET && totalAfter > BUDGET
