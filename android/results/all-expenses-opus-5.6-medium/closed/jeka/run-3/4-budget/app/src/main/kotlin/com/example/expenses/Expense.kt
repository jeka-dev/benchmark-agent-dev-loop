package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** [amount] always has a scale of 2, so that sums are exact to the cent. */
data class Expense(val id: Long, val label: String, val amount: BigDecimal)

fun List<Expense>.total(): BigDecimal = fold(BigDecimal("0.00")) { sum, expense -> sum + expense.amount }

/** Returns the list with the new expense first, or null when the label or the amount is not valid. */
fun List<Expense>.plusExpense(label: String, amount: String): List<Expense>? {
    val validLabel = label.trim().ifEmpty { return null }
    val validAmount = parseAmount(amount) ?: return null
    val id = (maxOfOrNull { it.id } ?: 0) + 1
    return listOf(Expense(id, validLabel, validAmount)) + this
}

fun List<Expense>.minusExpense(id: Long): List<Expense> = filterNot { it.id == id }
