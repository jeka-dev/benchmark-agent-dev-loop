package com.example.expenses

import java.math.BigDecimal

/** What the user typed, once validated. */
data class NewExpense(val label: String, val amount: BigDecimal)

// [0-9] and not \d, which also matches non-ASCII digits on Android.
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount, with a scale of 2, or null if [text] is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Returns the expense to add, or null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim().ifEmpty { return null }
    return parseAmount(amount)?.let { NewExpense(trimmed, it) }
}

/** Formats as `12.50 €`, whatever the locale of the device. */
fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"

fun total(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
