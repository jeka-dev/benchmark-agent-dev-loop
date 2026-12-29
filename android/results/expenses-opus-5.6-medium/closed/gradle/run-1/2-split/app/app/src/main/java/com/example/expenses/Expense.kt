package com.example.expenses

import com.example.core.Money

data class Expense(val id: Long, val label: String, val amount: Money)

/** Where the expenses are kept between two runs of the application. */
interface ExpenseStore {
    /** All the expenses, the newest first. */
    fun load(): List<Expense>

    /** Saves a new expense, and returns it with its id. */
    fun insert(label: String, amount: Money): Expense

    fun delete(id: Long)
}
