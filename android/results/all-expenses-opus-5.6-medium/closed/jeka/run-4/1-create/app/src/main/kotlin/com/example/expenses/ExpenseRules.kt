package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

/** An expense as entered by the user, once validated. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

// Not \d, which also matches non-ASCII digits on Android.
private val AMOUNT_PATTERN = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the amount, with a scale of 2, or null if [text] is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT_PATTERN::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Returns the expense to add, or null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmedLabel = label.trim()
    if (trimmedLabel.isEmpty()) return null
    return parseAmount(amount)?.let { ExpenseInput(trimmedLabel, it) }
}

/** Formats as `12.50 €`, whatever the locale. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { total, expense -> total + expense.amount }
