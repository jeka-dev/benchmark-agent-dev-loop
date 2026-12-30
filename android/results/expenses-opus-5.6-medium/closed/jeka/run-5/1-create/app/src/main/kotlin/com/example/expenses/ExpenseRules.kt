package com.example.expenses

import java.math.BigDecimal

/** The rules of the application, free of any Android class. Amounts are exact decimals, never floating point. */

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** What the user typed, once checked. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** The amount written as `12`, `12.5` or `12.50`, or null when it is not valid. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let { BigDecimal(it).setScale(2) }?.takeIf { it.signum() > 0 }

/** The expense to add, or null when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim().ifEmpty { return null }
    return NewExpense(trimmed, parseAmount(amount) ?: return null)
}

fun totalOf(amounts: Iterable<BigDecimal>): BigDecimal = amounts.fold(BigDecimal.ZERO, BigDecimal::add)

/** `12.50 €`, whatever the locale of the device. */
fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"
