package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

data class Expense(val id: Long, val label: String, val amount: BigDecimal)

/** What the user typed, once checked: a trimmed label and a positive amount. */
data class NewExpense(val label: String, val amount: BigDecimal)

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The amount written in [text], or null unless it is a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)?.let(::BigDecimal)?.takeIf { it.signum() > 0 }?.setScale(2)

/** The expense described by the two fields, or null when one of them is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return null
    return parseAmount(amount)?.let { NewExpense(trimmed, it) }
}

fun formatAmount(amount: BigDecimal): String =
    "${amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString()} €"

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
