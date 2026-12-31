package com.example.expenses

import android.app.Application

class ExpensesApplication : Application() {
    val repository by lazy {
        ExpenseRepository(ExpenseDatabase.open(this).expenseDao(), BudgetNotifier(this)::notifyExceeded)
    }
}
