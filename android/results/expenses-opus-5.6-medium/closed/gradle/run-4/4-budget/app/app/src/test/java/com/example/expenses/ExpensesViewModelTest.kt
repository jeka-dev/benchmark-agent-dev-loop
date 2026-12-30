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
    private val warnings = mutableListOf<BigDecimal>()
    private val viewModel = open()

    private fun open() = ExpensesViewModel(store) { warnings += it }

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
        assertEquals(viewModel.expenses, open().expenses)
        assertEquals(listOf("Tea", "Bread"), labels())
    }

    @Test
    fun `an amount typed with a comma is the same as with a point`() {
        assertTrue(viewModel.add("Pain", "12,5"))
        assertTrue(viewModel.add("Bread", "12.5"))
        assertEquals(List(2) { BigDecimal("12.50") }, store.load().map { it.amount })
        assertEquals(BigDecimal("25.00"), viewModel.total)
    }

    @Test
    fun `it warns once when the total goes over the budget`() {
        viewModel.add("Rent", "99.99")
        viewModel.add("Bread", "0.01")
        assertEquals(emptyList<BigDecimal>(), warnings)
        viewModel.add("Milk", "0.01")
        viewModel.add("Tea", "50")
        assertEquals(listOf(BigDecimal("100.01")), warnings)
    }

    @Test
    fun `it warns again only once the total came back to the budget`() {
        viewModel.add("Rent", "100")
        viewModel.add("Bread", "5")
        viewModel.add("Milk", "3")
        viewModel.delete(viewModel.expenses[0].id)
        viewModel.add("Milk", "4")
        assertEquals(listOf(BigDecimal("105.00")), warnings)

        viewModel.delete(viewModel.expenses[0].id)
        viewModel.delete(viewModel.expenses[0].id)
        assertEquals(BigDecimal("100.00"), viewModel.total)
        viewModel.add("Tea", "1")
        assertEquals(listOf(BigDecimal("105.00"), BigDecimal("101.00")), warnings)
    }

    @Test
    fun `it does not warn again after a restart`() {
        viewModel.add("Rent", "150")
        open().add("Bread", "1")
        assertEquals(listOf(BigDecimal("150.00")), warnings)
    }

    @Test
    fun `an expense that is not valid does not warn`() {
        viewModel.add("Rent", "100.001")
        viewModel.add(" ", "200")
        assertEquals(emptyList<BigDecimal>(), warnings)
    }
}
