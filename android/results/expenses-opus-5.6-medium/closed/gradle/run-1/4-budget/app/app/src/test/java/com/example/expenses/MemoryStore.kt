package com.example.expenses

import com.example.core.Money

/** A store that lasts as long as the test. */
class MemoryStore : ExpenseStore {
    private val saved = mutableListOf<Expense>()
    private var lastId = 0L

    override fun load() = saved.sortedByDescending { it.id }

    override fun insert(label: String, amount: Money) =
        Expense(++lastId, label, amount).also { saved += it }

    override fun delete(id: Long) {
        saved.removeAll { it.id == id }
    }
}
