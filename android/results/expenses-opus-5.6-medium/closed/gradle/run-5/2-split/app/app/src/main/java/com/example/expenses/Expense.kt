package com.example.expenses

import java.math.BigDecimal

/** [amount] is a [BigDecimal], so that sums are exact whatever their size. */
data class Expense(val id: Long, val label: String, val amount: BigDecimal)

fun Iterable<Expense>.total(): BigDecimal = fold(BigDecimal.ZERO) { sum, expense -> sum + expense.amount }
