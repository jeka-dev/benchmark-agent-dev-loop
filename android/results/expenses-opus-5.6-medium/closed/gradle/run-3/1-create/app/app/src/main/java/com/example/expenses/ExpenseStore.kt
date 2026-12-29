package com.example.expenses

/** Durable storage. The calls block, and return once the change is persisted. */
interface ExpenseStore {
    /** Returns all the expenses, the newest first. */
    fun loadAll(): List<Expense>

    fun insert(expense: NewExpense): Expense

    fun delete(id: Long)
}
