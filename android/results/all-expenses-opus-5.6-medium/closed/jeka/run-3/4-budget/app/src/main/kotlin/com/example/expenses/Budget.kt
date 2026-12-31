package com.example.expenses

import java.math.BigDecimal

val BUDGET = BigDecimal("100.00")

/**
 * Whether the total goes over the budget between the two lists. It is not the case when the total was already over it,
 * hence a single warning until the total comes back to the budget or less.
 */
fun goesOverBudget(before: List<Expense>, after: List<Expense>): Boolean =
    before.total() <= BUDGET && after.total() > BUDGET
