package com.example.expenses

import java.math.BigDecimal

// ASCII digits only: on Android, \d also matches the digits of other scripts.
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** What the user typed, once checked. The amount always has a scale of 2. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** Returns `null` when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return NewExpense(trimmedLabel, parsedAmount)
}

/** Parses a positive number with at most two decimals. Returns `null` for anything else. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"

fun formatTotal(amounts: Iterable<BigDecimal>): String =
    "Total: ${formatAmount(amounts.fold(BigDecimal.ZERO, BigDecimal::add))}"
