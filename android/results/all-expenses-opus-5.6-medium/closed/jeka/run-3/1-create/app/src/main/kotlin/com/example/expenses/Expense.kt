package com.example.expenses

import java.math.BigDecimal
import java.math.RoundingMode

/** [amount] always has a scale of 2, so that sums are exact to the cent. */
data class Expense(val id: Long, val label: String, val amount: BigDecimal)

private val AMOUNT = Regex("[0-9]+(\\.[0-9]{1,2})?")

/** Returns null when [text] is not a positive number with at most two decimals. */
fun parseAmount(text: String): BigDecimal? =
    text.takeIf(AMOUNT::matches)
        ?.let { BigDecimal(it).setScale(2) }
        ?.takeIf { it.signum() > 0 }

/** As `12.50 €`, whatever the language of the device. */
fun formatAmount(amount: BigDecimal): String =
    amount.setScale(2, RoundingMode.UNNECESSARY).toPlainString() + " €"

fun List<Expense>.total(): BigDecimal = fold(BigDecimal("0.00")) { sum, expense -> sum + expense.amount }

/** Returns the list with the new expense first, or null when the label or the amount is not valid. */
fun List<Expense>.plusExpense(label: String, amount: String): List<Expense>? {
    val validLabel = label.trim().ifEmpty { return null }
    val validAmount = parseAmount(amount) ?: return null
    val id = (maxOfOrNull { it.id } ?: 0) + 1
    return listOf(Expense(id, validLabel, validAmount)) + this
}

fun List<Expense>.minusExpense(id: Long): List<Expense> = filterNot { it.id == id }
