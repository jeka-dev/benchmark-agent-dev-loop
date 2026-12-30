package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user enters: a trimmed, non-blank label and a positive amount with two decimals. */
data class NewExpense(val label: String, val amount: BigDecimal)

/** A stored expense. Ids increase: the newest expense has the greatest one. */
data class Expense(val id: Long, val label: String, val amount: BigDecimal)

/** Returns the expense described by the two fields, or null when either one is not valid. */
fun parseExpense(label: String, amount: String): NewExpense? {
    val trimmed = label.trim().ifEmpty { return null }
    return NewExpense(trimmed, parseAmount(amount) ?: return null)
}

fun List<Expense>.total(): BigDecimal = fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
