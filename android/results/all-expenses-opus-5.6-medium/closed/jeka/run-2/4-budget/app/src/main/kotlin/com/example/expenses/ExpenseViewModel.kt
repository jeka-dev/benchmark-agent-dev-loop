package com.example.expenses

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import java.math.BigDecimal
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ExpenseViewModel(
    private val dao: ExpenseDao,
    private val onBudgetExceeded: (total: BigDecimal) -> Unit,
) : ViewModel() {

    val expenses: StateFlow<List<Expense>> = dao.newestFirst()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Returns `false`, without adding anything, if the input is not valid. */
    fun add(label: String, amount: String): Boolean {
        val input = parseExpense(label, amount) ?: return false
        val expense = Expense(label = input.label, amount = input.amount)
        viewModelScope.launch {
            // Once the expense is recorded, the warning must follow, even if the screen is closed meanwhile.
            withContext(NonCancellable) {
                val before = total(dao.insertAfter(expense))
                val after = before + expense.amount
                if (goesOverBudget(before, after)) onBudgetExceeded(after)
            }
        }
        return true
    }

    fun delete(expense: Expense) {
        viewModelScope.launch { dao.delete(expense.id) }
    }

    companion object {
        val Factory = viewModelFactory {
            initializer {
                val application = checkNotNull(this[APPLICATION_KEY])
                ExpenseViewModel(
                    dao = ExpenseDatabase.get(application).expenseDao(),
                    onBudgetExceeded = BudgetNotifier(application)::notifyExceeded,
                )
            }
        }
    }
}
