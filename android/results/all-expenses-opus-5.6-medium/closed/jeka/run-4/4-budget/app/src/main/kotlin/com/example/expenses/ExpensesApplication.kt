package com.example.expenses

import android.app.Application
import androidx.room.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class ExpensesApplication : Application() {
    val database: ExpenseDatabase by lazy {
        Room.databaseBuilder(this, ExpenseDatabase::class.java, "expenses.db").build()
    }

    /** For the writes, which must complete even if the screen is closed meanwhile. */
    val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
}
