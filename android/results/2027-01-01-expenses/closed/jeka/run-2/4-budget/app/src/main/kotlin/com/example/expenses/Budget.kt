package com.example.expenses

import java.math.BigDecimal

val BUDGET: BigDecimal = BigDecimal("100.00")

/**
 * Tells whether an expense makes the total go over the budget. This is not the case if the total was already over it:
 * the user is warned once, until the total comes back to the budget or less.
 */
fun goesOverBudget(totalBefore: BigDecimal, totalAfter: BigDecimal): Boolean =
    totalBefore <= BUDGET && totalAfter > BUDGET
