package com.example.expenses

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ExpensesApplication : Application() {
    val repository by lazy {
        ExpenseRepository(
            store = SqliteExpenseStore(this),
            scope = CoroutineScope(SupervisorJob()),
            ioDispatcher = Dispatchers.IO,
            onBudgetExceeded = BudgetNotifier(this)::notifyExceeded,
        )
    }
}
