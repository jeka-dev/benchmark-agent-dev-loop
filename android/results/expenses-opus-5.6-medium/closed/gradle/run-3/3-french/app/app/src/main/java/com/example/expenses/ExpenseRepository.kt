package com.example.expenses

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
 */
class ExpenseRepository(
    private val store: ExpenseStore,
    private val scope: CoroutineScope,
    ioDispatcher: CoroutineDispatcher,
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
        _expenses.value = listOf(stored) + _expenses.value.orEmpty()
    }

    fun delete(id: Long) = execute {
        store.delete(id)
        _expenses.value = _expenses.value.orEmpty().filterNot { it.id == id }
    }

    private fun execute(task: () -> Unit) {
        scope.launch(serialDispatcher) { task() }
    }
}
