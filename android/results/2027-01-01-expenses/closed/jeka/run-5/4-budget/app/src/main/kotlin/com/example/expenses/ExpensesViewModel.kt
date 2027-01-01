package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.math.BigDecimal

class ExpensesViewModel(
    private val dao: ExpenseDao,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit,
) : ViewModel() {

    val expenses: StateFlow<List<Expense>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns false, and adds nothing, if the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val expense = parseExpense(label, amount) ?: return false
        write {
            val change = dao.add(expense)
            if (change.goesOverBudget) onBudgetExceeded(change.after)
        }
        return true
    }

    fun delete(expense: Expense) = write { dao.delete(expense.id) }

    /** A write completes even if the user leaves the screen meanwhile. */
    private fun write(action: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { action() } }
    }
}
