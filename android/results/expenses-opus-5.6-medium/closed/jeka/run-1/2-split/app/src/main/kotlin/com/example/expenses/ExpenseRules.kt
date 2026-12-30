package com.example.expenses

import com.example.core.formatAmount
import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once checked. The amount always has a scale of 2. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns `null` when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return NewExpense(trimmedLabel, parsedAmount)
}

fun formatTotal(amounts: Iterable<BigDecimal>): String =
    "Total: ${formatAmount(amounts.fold(BigDecimal.ZERO, BigDecimal::add))}"
