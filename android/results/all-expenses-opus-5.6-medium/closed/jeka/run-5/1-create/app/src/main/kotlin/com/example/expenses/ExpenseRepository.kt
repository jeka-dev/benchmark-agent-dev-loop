package com.example.expenses

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch

class ExpenseRepository(private val dao: ExpenseDao) {

    // One write at a time, in the order of the calls. It outlives the screen, so that leaving it doesn't cancel a write.
    private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    val expenses: Flow<List<Expense>> = dao.observeNewestFirst()

    fun add(expense: NewExpense): Job = writes.launch { dao.insert(Expense(expense.label, expense.amount)) }

    fun delete(expense: Expense): Job = writes.launch { dao.delete(expense.id) }
}
