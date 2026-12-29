package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

// [0-9] rather than \d, which also matches non-ASCII digits on Android.
private val AMOUNT_FORMAT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** What the user asks to add, once validated. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns the expense described by the content of the two fields, or null if it is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return NewExpense(trimmedLabel, parsedAmount)
}

/** Returns the amount if it is a positive number with at most two decimals, or null. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_FORMAT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }

/** Always a dot and two decimals, whatever the language of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun total(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal.ZERO, BigDecimal::add)
