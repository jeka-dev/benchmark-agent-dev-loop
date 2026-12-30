package com.example.expenses

import com.example.core.Money
import java.math.BigInteger

/** The budget, 100 €. A total equal to it is not over it. */
val BUDGET = Money(BigInteger.valueOf(100_00))

/**
 * Whether the budget is exceeded by going from the total [before] to the total [after].
 * It is not when the total was over the budget already: this is what keeps the application from
 * notifying at each expense, even after a restart, without anything more to save.
 */
fun goesOverBudget(before: Money, after: Money): Boolean = before <= BUDGET && after > BUDGET
