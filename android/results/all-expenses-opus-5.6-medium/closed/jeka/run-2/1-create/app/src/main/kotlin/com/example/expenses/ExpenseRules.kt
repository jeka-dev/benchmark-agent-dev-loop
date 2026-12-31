package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

/** What the user typed, once validated. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

private val AMOUNT_FORMAT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns the positive amount written in [text], with two decimals, or `null` if it is not valid. */
fun parseAmount(text: String): BigDecimal? {
    if (!AMOUNT_FORMAT.matches(text)) return null
    return BigDecimal(text).setScale(2).takeIf { it.signum() > 0 }
}

/** Returns the expense described by the two fields, or `null` if one of them is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmedLabel = label.trim().ifEmpty { return null }
    val parsedAmount = parseAmount(amount) ?: return null
    return ExpenseInput(trimmedLabel, parsedAmount)
}

/** Formats as `12.50 €`, whatever the language of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun total(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
