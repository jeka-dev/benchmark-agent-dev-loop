package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.math.BigDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ExpensesViewModel(
    private val dao: ExpenseDao,
    private val writeScope: CoroutineScope,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit,
) : ViewModel() {

    /** The newest first, or `null` until they are loaded. */
    val expenses: StateFlow<List<Expense>?> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Returns `false`, without adding anything, when the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val expense = parseExpense(label, amount) ?: return false
        writeScope.launch {
            val total = dao.insertAndGetTotal(Expense(label = expense.label, amount = expense.amount))
            if (exceedsBudget(before = total - expense.amount, after = total)) onBudgetExceeded(total)
        }
        return true
    }

    fun delete(expense: Expense) {
        writeScope.launch { dao.delete(expense.id) }
    }
}
