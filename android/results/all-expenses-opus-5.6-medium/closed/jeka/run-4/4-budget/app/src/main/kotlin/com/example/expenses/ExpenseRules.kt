package com.example.expenses

import com.example.core.parseAmount
import java.math.BigDecimal

/** An expense as entered by the user, once validated. */
data class ExpenseInput(val label: String, val amount: BigDecimal)

/** Returns the expense to add, or null if the label is blank or the amount is not valid. */
fun parseExpense(label: String, amount: String): ExpenseInput? {
    val trimmedLabel = label.trim()
    if (trimmedLabel.isEmpty()) return null
    return parseAmount(amount)?.let { ExpenseInput(trimmedLabel, it) }
}

fun totalOf(expenses: List<Expense>): BigDecimal =
    expenses.fold(BigDecimal.ZERO) { total, expense -> total + expense.amount }

val BUDGET = BigDecimal(100)

/** Whether an expense makes the total go over the budget: false if the total was over it already. */
fun goesOverBudget(totalBefore: BigDecimal, totalAfter: BigDecimal): Boolean =
    totalBefore <= BUDGET && totalAfter > BUDGET
