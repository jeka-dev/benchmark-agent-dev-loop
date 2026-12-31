package com.example.expenses

import java.math.BigDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * There is one for the whole application.
 *
 * @param writeScope outlives the screen, so that closing it does not cancel a write.
 * @param onBudgetExceeded receives the total, when an expense makes it go over the budget.
 */
class ExpenseRepository(
    private val dao: ExpenseDao,
    private val writeScope: CoroutineScope,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit,
) {

    val newestFirst: Flow<List<Expense>> = dao.observeNewestFirst()

    // Fair: with UNDISPATCHED, the writes are done one by one, in the order of the calls.
    private val writes = Mutex()

    fun add(expense: NewExpense) = write {
        val totalBefore = totalOf(dao.amounts())
        dao.insert(Expense(label = expense.label, amount = expense.amount))
        val totalAfter = totalBefore + expense.amount
        if (goesOverBudget(totalBefore, totalAfter)) onBudgetExceeded(totalAfter)
    }

    fun delete(expense: Expense) = write { dao.delete(expense.id) }

    private fun write(action: suspend () -> Unit) {
        writeScope.launch(start = CoroutineStart.UNDISPATCHED) { writes.withLock { action() } }
    }
}
