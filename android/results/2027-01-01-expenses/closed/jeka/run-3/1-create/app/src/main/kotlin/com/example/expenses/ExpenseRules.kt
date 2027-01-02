package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

/** What the user typed, once checked. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

// [0-9] and not \d, which also matches the digits of other scripts on Android.
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The amount, or null if [text] is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** The expense to add, or null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmed = label.trim().ifEmpty { return null }
    return parseAmount(amount)?.let { ExpenseInput(trimmed, it) }
}

fun formatAmount(amount: BigDecimal): String =
    "${amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()} €"

fun total(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal.ZERO, BigDecimal::add)
