package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** An expense the user is allowed to add: a trimmed, non-blank label and a positive amount. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns the expense described by the two fields, or null if one of them is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return NewExpense(trimmedLabel, parsedAmount)
}

fun totalOf(amounts: Iterable<BigDecimal>): BigDecimal =
    amounts.fold(BigDecimal.ZERO, BigDecimal::add)
