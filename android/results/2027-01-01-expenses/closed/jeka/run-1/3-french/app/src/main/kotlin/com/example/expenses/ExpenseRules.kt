package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** What the user typed, once validated. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

/** Returns null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmed = label.trim().ifEmpty { return null }
    return ExpenseInput(trimmed, parseAmount(amount) ?: return null)
}

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
