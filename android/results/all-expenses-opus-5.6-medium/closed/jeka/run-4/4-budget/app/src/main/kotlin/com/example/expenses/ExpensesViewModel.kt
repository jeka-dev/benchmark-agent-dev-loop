package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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

    val expenses: StateFlow<List<Expense>> =
        dao.observeNewestFirst().stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Adds the expense and returns true, or does nothing and returns false if the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val input = parseExpense(label, amount) ?: return false
        writeScope.launch {
            val totals = dao.insertAndGetTotals(Expense(label = input.label, amount = input.amount))
            if (goesOverBudget(totals.before, totals.after)) onBudgetExceeded(totals.after)
        }
        return true
    }

    fun delete(expense: Expense) {
        writeScope.launch { dao.delete(expense.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ExpensesApplication
                ExpensesViewModel(
                    application.database.expenseDao(),
                    application.writeScope,
                    BudgetNotifier(application)::notifyExceeded,
                )
            }
        }
    }
}
