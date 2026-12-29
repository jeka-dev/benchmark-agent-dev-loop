package com.example.expenses

import java.math.BigDecimal

/** The rule on the budget, free of any Android class. */

val BUDGET: BigDecimal = BigDecimal("100.00")

/** Whether the total goes over the budget with this expense: not when it was already over it. */
fun goesOverBudget(totalBefore: BigDecimal, totalAfter: BigDecimal): Boolean =
    totalBefore <= BUDGET && totalAfter > BUDGET
