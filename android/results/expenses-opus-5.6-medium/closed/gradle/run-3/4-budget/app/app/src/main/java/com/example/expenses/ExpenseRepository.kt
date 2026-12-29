package com.example.expenses

import java.math.BigDecimal
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The expenses shown by the application. A change is published only once it is stored.
 *
 * [scope] outlives the screen, so that leaving it never cancels a change. Work runs on
 * [ioDispatcher] one task at a time, in the order of the calls.
 *
 * [onBudgetExceeded] is called when an added expense makes the total go over the budget.
 */
class ExpenseRepository(
    private val store: ExpenseStore,
    private val scope: CoroutineScope,
    ioDispatcher: CoroutineDispatcher,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit,
) {
    private val serialDispatcher = ioDispatcher.limitedParallelism(1)
    private val _expenses = MutableStateFlow<List<Expense>?>(null)

    /** The expenses, the newest first, or null until they are loaded. */
    val expenses: StateFlow<List<Expense>?> = _expenses.asStateFlow()

    init {
        execute { _expenses.value = store.loadAll() }
    }

    fun add(expense: NewExpense) = execute {
        val stored = store.insert(expense)
        val before = _expenses.value.orEmpty()
        val after = listOf(stored) + before
        _expenses.value = after
        if (goesOverBudget(before.total(), after.total())) onBudgetExceeded(after.total())
    }

    fun delete(id: Long) = execute {
        store.delete(id)
        _expenses.value = _expenses.value.orEmpty().filterNot { it.id == id }
    }

    private fun execute(task: () -> Unit) {
        scope.launch(serialDispatcher) { task() }
    }
}
