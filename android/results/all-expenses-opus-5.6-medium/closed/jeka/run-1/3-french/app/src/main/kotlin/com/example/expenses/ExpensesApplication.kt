package com.example.expenses

import android.app.Application
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob

class ExpensesApplication : Application() {

    val database by lazy { ExpenseDatabase.open(this) }

    /** For the writes, that must complete even if the screen is closed meanwhile. */
    val writeScope = CoroutineScope(SupervisorJob())
}
