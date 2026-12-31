package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

/** An expense the user is allowed to add: a trimmed, non-blank label and a positive amount. */
data class NewExpense(val label: String, val amount: BigDecimal)

private val AMOUNT_PATTERN = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount written in [text], or null if it is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_PATTERN::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Returns the expense described by the two fields, or null if one of them is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return NewExpense(trimmedLabel, parsedAmount)
}

/** Same format whatever the language of the device, as `12.50 €`. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun totalOf(amounts: Iterable<BigDecimal>): BigDecimal =
    amounts.fold(BigDecimal.ZERO, BigDecimal::add)
