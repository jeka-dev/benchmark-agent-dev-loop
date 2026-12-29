package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** The rules of the application, free of any Android class. Those on amounts are in the core module. */

/** What the user typed, once checked. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** The expense to add, or null when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim().ifEmpty { return null }
    return NewExpense(trimmed, parseAmount(amount) ?: return null)
}

fun totalOf(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal.ZERO, BigDecimal::add)
