package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** An expense. [amount] always has a scale of 2, so sums are exact to the cent. */
data class Expense(val id: Long, val label: String, val amount: BigDecimal)

/** What the user typed, once checked. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

/** Returns null when the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return null
    return parseAmount(amount)?.let { ExpenseInput(trimmed, it) }
}

fun List<Expense>.total(): BigDecimal =
    fold(BigDecimal.ZERO.setScale(2)) { sum, expense -> sum + expense.amount }
