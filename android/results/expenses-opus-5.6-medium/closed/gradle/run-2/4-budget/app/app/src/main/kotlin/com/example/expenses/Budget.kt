package com.example.expenses

import java.math.BigDecimal

private val BUDGET = BigDecimal("100.00")

/**
 * Whether an expense which changes the total from [before] to [after] makes it go over the budget.
 * It is false when the total already was over the budget, so the user is warned only once.
 */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean =
    before <= BUDGET && after > BUDGET
