package com.example.expenses

import java.math.BigDecimal

/** What the user enters: a trimmed, non-blank label and a positive amount with two decimals. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** A stored expense. Ids increase: the newest expense has the greatest one. */
data class Expense(val id: Long, val label: String, val amount: BigDecimal)

// [0-9] and not \d, which also matches non-ASCII digits on Android.
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount written in [text], with two decimals, or null when it is not valid. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Returns the expense described by the two fields, or null when either one is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim().ifEmpty { return null }
    return NewExpense(trimmed, parseAmount(amount) ?: return null)
}

/** Formats an amount as `12.50 €`, whatever the locale of the device. */
fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"

fun List<Expense>.total(): BigDecimal = fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
