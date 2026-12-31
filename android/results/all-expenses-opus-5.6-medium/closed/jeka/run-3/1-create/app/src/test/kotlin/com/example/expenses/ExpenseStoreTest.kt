package com.example.expenses

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExpenseStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file by lazy { File(folder.root, "expenses.txt") }

    @Test
    fun `is empty at first`() {
        assertEquals(emptyList<Expense>(), ExpenseStore(file).load())
    }

    @Test
    fun `reads back what was saved, in the same order`() {
        val expenses = listOf("Café 100% & co", "a\nb\tc", "寿司 🍣", "1 + 1").fold(emptyList<Expense>()) { list, label ->
            list.plusExpense(label, "12.5")!!
        }
        ExpenseStore(file).save(expenses)
        assertEquals(expenses, ExpenseStore(file).load())
    }

    @Test
    fun `replaces the former content`() {
        val expenses = emptyList<Expense>().plusExpense("Bread", "1")!!
        ExpenseStore(file).save(expenses)
        ExpenseStore(file).save(emptyList())
        assertEquals(emptyList<Expense>(), ExpenseStore(file).load())
    }
}
