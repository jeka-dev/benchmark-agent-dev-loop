package com.example.expenses

import java.math.BigDecimal

val BUDGET: BigDecimal = BigDecimal("100.00")

/**
 * Whether going from the total [before] to the total [after] goes over the budget. It is false when
 * the budget was exceeded already, so that there is one warning each time, and not one per expense.
 */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean = before <= BUDGET && after > BUDGET
