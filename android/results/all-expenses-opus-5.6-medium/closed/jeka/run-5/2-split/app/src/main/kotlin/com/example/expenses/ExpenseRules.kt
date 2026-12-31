package com.example.expenses

import com.example.core.formatAmount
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

fun formatTotal(amounts: Iterable<BigDecimal>): String = "Total: ${formatAmount(totalOf(amounts))}"
