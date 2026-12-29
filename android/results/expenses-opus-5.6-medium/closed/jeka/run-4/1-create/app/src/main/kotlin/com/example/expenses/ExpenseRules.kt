package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** The label without its leading and trailing spaces, or null when it is blank. */
fun parseLabel(input: String): String? = input.trim().ifEmpty { null }

/** The amount, with a scale of 2, or null when it is not a positive number with at most two decimals. */
fun parseAmount(input: String): BigDecimal? =
    input.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** The expense to add, or null when the label or the amount is not valid. */
fun parseExpense(label: String, amount: String): Expense? {
    return Expense(
        label = parseLabel(label) ?: return null,
        amount = parseAmount(amount) ?: return null,
    )
}

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { total, expense -> total + expense.amount }

/** Does not depend on the language of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"
