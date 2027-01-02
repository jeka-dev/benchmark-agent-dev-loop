package com.example.expenses

import java.math.BigDecimal

val BUDGET = BigDecimal("100.00")

/** The total before and after an expense is added. */
data class TotalChange(val before: BigDecimal, val after: BigDecimal) {

    /** False when the total was already over the budget: the user has been notified. */
    val goesOverBudget: Boolean get() = before <= BUDGET && after > BUDGET
}
