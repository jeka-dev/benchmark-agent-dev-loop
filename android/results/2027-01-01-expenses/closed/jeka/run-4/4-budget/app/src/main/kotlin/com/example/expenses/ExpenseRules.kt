package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once validated. The amount always has two decimals. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns null when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim()
    val parsedAmount = parseAmount(amount)
    return if (trimmedLabel.isEmpty() || parsedAmount == null) null else NewExpense(trimmedLabel, parsedAmount)
}

fun total(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal("0.00"), BigDecimal::add)
