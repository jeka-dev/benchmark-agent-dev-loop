package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** @param writeScope outlives the screen, so that closing it does not cancel a write. */
class ExpensesViewModel(
    private val dao: ExpenseDao,
    private val writeScope: CoroutineScope,
) : ViewModel() {

    /** The newest first. */
    val expenses: StateFlow<List<Expense>> = dao.observeNewestFirst()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // Fair: with UNDISPATCHED, the writes are done in the order of the calls.
    private val writes = Mutex()

    fun add(expense: NewExpense) =
        write { dao.insert(Expense(label = expense.label, amount = expense.amount)) }

    fun delete(expense: Expense) = write { dao.delete(expense.id) }

    private fun write(action: suspend () -> Unit) {
        writeScope.launch(start = CoroutineStart.UNDISPATCHED) { writes.withLock { action() } }
    }
}
