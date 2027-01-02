package com.example.expenses

import android.app.Application

class ExpensesApplication : Application() {

    val database by lazy { ExpenseDatabase.open(this) }
}
