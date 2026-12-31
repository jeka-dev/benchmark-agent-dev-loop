package com.example.expenses

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class ExpensesApplication : Application() {

    val repository by lazy {
        ExpenseRepository(
            dao = ExpenseDatabase.open(this).expenseDao(),
            writeScope = CoroutineScope(SupervisorJob()),
            onBudgetExceeded = { total -> notifyBudgetExceeded(this, total) },
        )
    }
}
