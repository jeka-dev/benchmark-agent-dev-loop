package com.example.expenses

import android.app.Application
import java.io.File

class ExpensesApplication : Application() {
    /** Shared by the whole process, so that a single book writes the file. */
    val book by lazy {
        ExpenseBook(ExpenseStore(File(filesDir, "expenses.tsv")), BudgetNotifier(this)::notifyExceeded)
    }
}
