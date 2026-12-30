package com.example.expenses

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The expenses, the newest first. Each change is saved before it is published.
 *
 * [scope] must run one coroutine at a time, in order, and live as long as the process, so that
 * closing the screen does not cancel a change.
 */
class ExpenseRepository(private val file: ExpenseFile, private val scope: CoroutineScope) {

    private val state = MutableStateFlow<List<Expense>?>(null)

    /** Null until the file is read. */
    val expenses: StateFlow<List<Expense>?> = state.asStateFlow()

    init {
        scope.launch { state.value = file.read() }
    }

    /** Returns false, and does nothing, when the label or the amount is not valid. */
    fun add(label: String, amount: String): Boolean {
        val input = parseExpense(label, amount) ?: return false
        change { expenses ->
            val id = (expenses.firstOrNull()?.id ?: 0) + 1
            listOf(Expense(id, input.label, input.amount)) + expenses
        }
        return true
    }

    fun delete(id: Long) = change { expenses -> expenses.filterNot { it.id == id } }

    private fun change(transform: (List<Expense>) -> List<Expense>) {
        scope.launch {
            val changed = transform(state.value.orEmpty())
            file.write(changed)
            state.value = changed
        }
    }
}
