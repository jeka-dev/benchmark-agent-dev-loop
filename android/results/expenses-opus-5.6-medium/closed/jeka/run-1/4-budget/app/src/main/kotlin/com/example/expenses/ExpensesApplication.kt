package com.example.expenses

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ExpensesApplication : Application() {
    val database by lazy { ExpenseDatabase.open(this) }

    val budgetNotifier by lazy { BudgetNotifier(this) }

    /** Outlives the screen, so that leaving it does not cancel a write. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
