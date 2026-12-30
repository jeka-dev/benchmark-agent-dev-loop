package com.example.expenses

import android.app.Application
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers

class ExpensesApplication : Application() {
    val repository by lazy {
        ExpenseRepository(
            ExpenseFile(File(filesDir, "expenses")),
            CoroutineScope(Dispatchers.IO.limitedParallelism(1)),
            onBudgetExceeded = { total -> notifyBudgetExceeded(this, total) },
        )
    }
}
