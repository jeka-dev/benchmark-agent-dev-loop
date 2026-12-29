package com.example.expenses

import com.example.core.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpensesViewModelTest {

    private val store = MemoryStore()
    private val viewModel = ExpensesViewModel(store)

    @Test
    fun `is empty at first`() {
        assertEquals(emptyList<Expense>(), viewModel.expenses)
        assertEquals("0.00", viewModel.total.toString())
    }

    @Test
    fun `adds the newest first, and totals`() {
        assertTrue(viewModel.add("Bread", "12.5"))
        assertTrue(viewModel.add("Milk", "7.80"))

        assertEquals(listOf("Milk 7.80", "Bread 12.50"), viewModel.shown())
        assertEquals("20.30", viewModel.total.toString())
    }

    @Test
    fun `adds an amount typed with a comma as with a point`() {
        assertTrue(viewModel.add("Bread", "12,5"))
        assertTrue(viewModel.add("Milk", "7.80"))

        assertEquals(listOf("Milk 7.80", "Bread 12.50"), viewModel.shown())
        assertEquals("20.30", viewModel.total.toString())
    }

    @Test
    fun `trims the label, but not inside it`() {
        viewModel.add("  Rye  bread ", "1")
        assertEquals("Rye  bread", viewModel.expenses.single().label)
    }

    @Test
    fun `does nothing when the label is blank or the amount is not valid`() {
        viewModel.add("Bread", "1")
        for ((label, amount) in listOf("" to "1", "   " to "1", "Milk" to "", "Milk" to "0", "Milk" to "1.234")) {
            assertFalse("<$label> <$amount>", viewModel.add(label, amount))
        }
        assertEquals(listOf("Bread 1.00"), viewModel.shown())
        assertEquals(viewModel.expenses, store.load())
    }

    @Test
    fun `deletes only the given expense, even among identical ones`() {
        repeat(3) { viewModel.add("Bread", "1.10") }
        val (newest, middle, oldest) = viewModel.expenses

        viewModel.delete(middle.id)

        assertEquals(listOf(newest, oldest), viewModel.expenses)
        assertEquals("2.20", viewModel.total.toString())
    }

    @Test
    fun `finds the same expenses when started again`() {
        viewModel.add("Bread", "12.50")
        viewModel.add("Milk", "7.80")
        viewModel.add("Eggs", "3")
        viewModel.delete(viewModel.expenses[1].id)

        val restarted = ExpensesViewModel(store)

        assertEquals(listOf("Eggs 3.00", "Bread 12.50"), restarted.shown())
        assertEquals("15.50", restarted.total.toString())
    }

    private fun ExpensesViewModel.shown() = expenses.map { "${it.label} ${it.amount}" }

    private class MemoryStore : ExpenseStore {
        private val saved = mutableListOf<Expense>()
        private var lastId = 0L

        override fun load() = saved.sortedByDescending { it.id }

        override fun insert(label: String, amount: Money) =
            Expense(++lastId, label, amount).also { saved += it }

        override fun delete(id: Long) {
            saved.removeAll { it.id == id }
        }
    }
}
