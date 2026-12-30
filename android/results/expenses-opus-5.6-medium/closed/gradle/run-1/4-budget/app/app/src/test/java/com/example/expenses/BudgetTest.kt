package com.example.expenses

import com.example.core.Money
import org.junit.Assert.assertEquals
import org.junit.Test

class BudgetTest {

    private val notified = mutableListOf<String>()
    private val store = MemoryStore()
    private var viewModel = start()

    @Test
    fun `a total of exactly the budget is not over it`() {
        add("60", "40")
        assertNotified()
        add("0.01")
        assertNotified("100.01")
    }

    @Test
    fun `a single expense can exceed the budget`() {
        add("250,5")
        assertNotified("250.50")
    }

    @Test
    fun `does not notify again for the next expenses`() {
        add("99", "2", "3", "500")
        assertNotified("101.00")
    }

    @Test
    fun `notifies again once the total came back to exactly the budget`() {
        add("100", "5")
        deleteNewest()
        assertNotified("105.00")
        add("7")
        assertNotified("105.00", "107.00")
    }

    @Test
    fun `does not notify again when a deletion leaves the total over the budget`() {
        add("101", "5")
        deleteNewest()
        add("7")
        assertNotified("101.00")
    }

    @Test
    fun `does not notify for an expense that is not added`() {
        add("100")
        viewModel.add(" ", "5")
        viewModel.add("Bread", "0")
        assertNotified()
    }

    @Test
    fun `remembers whether the budget was exceeded when started again`() {
        add("101")
        viewModel = start()
        add("1")
        assertNotified("101.00")

        deleteNewest()
        deleteNewest()
        viewModel = start()
        assertNotified("101.00")
        add("102")
        assertNotified("101.00", "102.00")
    }

    private fun start() = ExpensesViewModel(store) { total: Money -> notified += total.toString() }

    private fun add(vararg amounts: String) = amounts.forEach { viewModel.add("Bread", it) }

    private fun deleteNewest() = viewModel.delete(viewModel.expenses.first().id)

    private fun assertNotified(vararg totals: String) = assertEquals(totals.toList(), notified)
}
