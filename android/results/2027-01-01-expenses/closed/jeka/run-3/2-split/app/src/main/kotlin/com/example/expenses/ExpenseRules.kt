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
