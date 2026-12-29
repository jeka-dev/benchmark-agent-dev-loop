package com.example.expenses

import java.math.BigDecimal

/** An expense. [amount] always has a scale of 2, so sums are exact to the cent. */
data class Expense(val id: Long, val label: String, val amount: BigDecimal)

/** What the user typed, once checked. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

// Not \d: on Android it also matches the digits of other scripts.
private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns null unless [text] is a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** Returns null when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return null
    return parseAmount(amount)?.let { ExpenseInput(trimmed, it) }
}

fun List<Expense>.total(): BigDecimal =
    fold(BigDecimal.ZERO.setScale(2)) { sum, expense -> sum + expense.amount }

/** Formats as `12.50 €`, whatever the locale. */
fun formatAmount(amount: BigDecimal): String = "${amount.setScale(2).toPlainString()} €"
