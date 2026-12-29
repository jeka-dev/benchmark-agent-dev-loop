package com.example.expenses

import java.math.BigDecimal

val BUDGET: BigDecimal = BigDecimal("100.00")

/**
 * Tells whether an expense that changes the total from [before] to [after] makes it go over the
 * budget. It does not when the total was already over it, so the user is warned only once.
 */
fun goesOverBudget(before: BigDecimal, after: BigDecimal): Boolean = before <= BUDGET && after > BUDGET
