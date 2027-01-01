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

class ExpensesViewModel(
    private val dao: ExpenseDao,
    private val onOverBudget: (total: BigDecimal) -> Unit,
) : ViewModel() {

    val expenses: StateFlow<List<Expense>> =
        dao.newestFirst().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns false, and adds nothing, if the label or the amount is not valid. */
    fun add(label: String, amount: String): Boolean {
        val input = parseExpense(label, amount) ?: return false
        viewModelScope.launch {
            // The warning must not be lost if the user leaves the screen once the expense is recorded
            withContext(NonCancellable) {
                val change = dao.add(Expense(label = input.label, amount = input.amount))
                if (change.goesOverBudget) onOverBudget(change.after)
            }
        }
        return true
    }

    fun delete(expense: Expense) {
        viewModelScope.launch { dao.delete(expense.id) }
    }
}
