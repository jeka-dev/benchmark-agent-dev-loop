package com.example.expenses

import java.math.BigDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

/** @param onBudgetExceeded receives the total, when an expense makes it go over the budget. */
class ExpenseRepository(private val dao: ExpenseDao, private val onBudgetExceeded: (total: BigDecimal) -> Unit) {

    // One write at a time, in the order of the calls. It outlives the screen, so that leaving it doesn't cancel a write.
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    val expenses: Flow<List<Expense>> = dao.observeNewestFirst()

    fun add(expense: NewExpense): Job = writes.launch {
        val before = totalOf(dao.amounts())
        dao.insert(Expense(expense.label, expense.amount))
        val after = before + expense.amount
        if (exceedsBudget(before, after)) onBudgetExceeded(after)
    }

    fun delete(expense: Expense): Job = writes.launch { dao.delete(expense.id) }
}
