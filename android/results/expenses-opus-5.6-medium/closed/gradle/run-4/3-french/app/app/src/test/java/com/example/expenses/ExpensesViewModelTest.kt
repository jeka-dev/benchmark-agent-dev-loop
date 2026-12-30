package com.example.expenses

import com.example.core.formatAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExpensesViewModelTest {

    private class FakeStore : ExpenseStore {
        private val rows = mutableListOf<Expense>()
        private var lastId = 0L

        override fun load() = rows.reversed()

        override fun add(expense: NewExpense) =
            Expense(++lastId, expense.label, expense.amount).also(rows::add)

        override fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }
    }

    private val store = FakeStore()
    private val viewModel = ExpensesViewModel(store)

    private fun labels() = viewModel.expenses.map { it.label }

    @Test
    fun `it is empty at first`() {
        assertEquals(emptyList<String>(), labels())
        assertEquals("0.00 €", formatAmount(viewModel.total, "."))
    }

    @Test
    fun `the newest expense comes first`() {
        assertTrue(viewModel.add("Bread", "12.5"))
        assertTrue(viewModel.add(" Milk ", "7.80"))
        assertEquals(listOf("Milk", "Bread"), labels())
        assertEquals(BigDecimal("20.30"), viewModel.total)
    }

    @Test
    fun `an expense that is not valid changes nothing`() {
        assertFalse(viewModel.add(" ", "1"))
        assertFalse(viewModel.add("Bread", "1.234"))
        assertEquals(emptyList<String>(), labels())
        assertEquals(emptyList<Expense>(), store.load())
    }

    @Test
    fun `deleting removes only that expense, even among equal ones`() {
        repeat(3) { viewModel.add("Bread", "1") }
        val ids = viewModel.expenses.map { it.id }
        viewModel.delete(ids[1])
        assertEquals(listOf(ids[0], ids[2]), viewModel.expenses.map { it.id })
        assertEquals(BigDecimal("2.00"), viewModel.total)
    }

    @Test
    fun `the changes are saved`() {
        viewModel.add("Bread", "12.5")
        viewModel.add("Milk", "7.8")
        viewModel.add("Tea", "3")
        viewModel.delete(viewModel.expenses[1].id)
        assertEquals(viewModel.expenses, ExpensesViewModel(store).expenses)
        assertEquals(listOf("Tea", "Bread"), labels())
    }

    @Test
    fun `an amount typed with a comma is the same as with a point`() {
        assertTrue(viewModel.add("Pain", "12,5"))
        assertTrue(viewModel.add("Bread", "12.5"))
        assertEquals(List(2) { BigDecimal("12.50") }, store.load().map { it.amount })
        assertEquals(BigDecimal("25.00"), viewModel.total)
    }
}
