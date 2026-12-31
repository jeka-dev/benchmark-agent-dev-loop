package com.example.expenses

import java.math.BigDecimal
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BudgetTest {

    private val dao = FakeDao()
    private val warnings = mutableListOf<String>()
    private val repository = newRepository()

    @Test
    fun `an expense goes over the budget when the total becomes more than 100`() {
        assertTrue(goesOverBudget(BigDecimal("0"), BigDecimal("100.01")))
        assertTrue(goesOverBudget(BigDecimal("100.00"), BigDecimal("100.01")))
        assertFalse(goesOverBudget(BigDecimal("0"), BigDecimal("100.00")))
        assertFalse(goesOverBudget(BigDecimal("100.01"), BigDecimal("100.02")))
    }

    @Test
    fun `warns once, with the total`() {
        add("60", "40")
        assertEquals(emptyList<String>(), warnings)
        add("0.01", "50", "200")
        assertEquals(listOf("100.01"), warnings)
    }

    @Test
    fun `warns again when the total came back to 100 or less in between`() {
        add("100", "20")
        deleteNewest()
        add("5")
        assertEquals(listOf("120.00", "105.00"), warnings)
    }

    @Test
    fun `does not warn again when the total stayed over 100 in between`() {
        add("101", "20")
        deleteNewest()
        add("5")
        assertEquals(listOf("101.00"), warnings)
    }

    @Test
    fun `does not warn again after a restart`() {
        add("101")
        newRepository().add(parseExpense("Bread", "5")!!)
        assertEquals(listOf("101.00"), warnings)
    }

    private fun newRepository() =
        ExpenseRepository(dao, CoroutineScope(Dispatchers.Unconfined)) { warnings += it.toPlainString() }

    private fun add(vararg amounts: String) = amounts.forEach { repository.add(parseExpense("Bread", it)!!) }

    private fun deleteNewest() = repository.delete(dao.expenses.value.first())

    private class FakeDao : ExpenseDao {

        val expenses = MutableStateFlow(emptyList<Expense>())
        private var lastId = 0L

        override fun observeNewestFirst() = expenses

        override suspend fun amounts() = expenses.value.map { it.amount }

        override suspend fun insert(expense: Expense) =
            expenses.update { listOf(expense.copy(id = ++lastId)) + it }

        override suspend fun delete(id: Long) = expenses.update { all -> all.filter { it.id != id } }
    }
}
