package com.example.expenses

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ExpensesApp : Application() {
    val database by lazy { ExpenseDatabase.open(this) }

    /** For the writes, which must complete even if the screen is closed right after. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
