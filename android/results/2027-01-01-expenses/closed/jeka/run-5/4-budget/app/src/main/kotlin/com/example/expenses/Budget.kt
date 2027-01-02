package com.example.expenses

import java.math.BigDecimal

val BUDGET: BigDecimal = BigDecimal(100)

/** The total of the expenses, before and after one of them is added. */
data class TotalChange(val before: BigDecimal, val after: BigDecimal) {

    /** False if the total was already over the budget: the user has been told. */
    val goesOverBudget: Boolean
        get() = before <= BUDGET && after > BUDGET
}
