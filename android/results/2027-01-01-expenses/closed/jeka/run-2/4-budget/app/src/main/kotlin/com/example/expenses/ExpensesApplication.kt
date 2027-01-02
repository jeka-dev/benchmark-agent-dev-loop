package com.example.expenses

import android.app.Application
import androidx.room.Room

class ExpensesApplication : Application() {
    val database: ExpenseDatabase by lazy {
        Room.databaseBuilder(this, ExpenseDatabase::class.java, "expenses.db").build()
    }
}
