package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

/** What the user typed, once validated. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

// [0-9] and not \d, which accepts the digits of other scripts on Android
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns null if [text] is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Returns null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmed = label.trim().ifEmpty { return null }
    return ExpenseInput(trimmed, parseAmount(amount) ?: return null)
}

fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
