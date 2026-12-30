package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.math.BigDecimal
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [onBudgetExceeded] receives the total, when an expense makes it go over the budget. */
class ExpensesViewModel(
    private val dao: ExpenseDao,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit,
) : ViewModel() {

    /** The newest first. */
    val expenses: StateFlow<List<Expense>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns false, and does nothing, when the label or the amount is not valid. */
    fun add(label: String, amount: String): Boolean {
        val expense = parseExpense(label, amount) ?: return false
        viewModelScope.launch {
            // Leaving the screen at once must not lose the warning of an expense which is recorded.
            withContext(NonCancellable) {
                val total = dao.add(Expense(label = expense.label, amount = expense.amount))
                if (goesOverBudget(total - expense.amount, total)) onBudgetExceeded(total)
            }
        }
        return true
    }

    fun delete(expense: Expense) {
        viewModelScope.launch { dao.delete(expense.id) }
    }
}
