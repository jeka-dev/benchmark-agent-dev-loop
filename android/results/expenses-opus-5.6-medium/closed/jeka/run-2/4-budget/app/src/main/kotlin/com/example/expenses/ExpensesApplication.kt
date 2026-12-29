package com.example.expenses

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ExpensesApplication : Application() {
    val database by lazy { ExpenseDatabase.open(this) }

    val budgetNotifier by lazy { BudgetNotifier(this) }

    /** For the writes, which must complete even if the screen is closed right after the tap. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
