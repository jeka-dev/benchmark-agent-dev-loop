package com.example.expenses

import java.math.BigDecimal
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRepositoryTest {
    private class FakeStore : ExpenseStore {
        val stored = mutableListOf<Expense>()
        private var lastId = 0L

        override fun loadAll() = stored.sortedByDescending { it.id }

        override fun insert(expense: NewExpense) =
            Expense(++lastId, expense.label, expense.amount).also { stored += it }

        override fun delete(id: Long) {
            stored.removeAll { it.id == id }
        }
    }

    private val store = FakeStore()
    private val warnings = mutableListOf<String>()

    private fun TestScope.repository() =
        ExpenseRepository(store, backgroundScope, StandardTestDispatcher(testScheduler)) { warnings += it.toPlainString() }

    private fun expense(label: String, amount: String = "1.00") = NewExpense(label, BigDecimal(amount))

    private fun ExpenseRepository.labels() = expenses.value?.map { it.label }

    @Test
    fun `is empty at first start`() = runTest {
        val repository = repository()
        assertNull(repository.expenses.value)
        runCurrent()
        assertEquals(emptyList<Expense>(), repository.expenses.value)
    }

    @Test
    fun `lists the newest first`() = runTest {
        val repository = repository()
        listOf("Bread", "Milk", "Apples").forEach { repository.add(expense(it)) }
        runCurrent()
        assertEquals(listOf("Apples", "Milk", "Bread"), repository.labels())
    }

    @Test
    fun `deletes only the given expense among identical ones`() = runTest {
        val repository = repository()
        repeat(3) { repository.add(expense("Bread")) }
        runCurrent()
        repository.delete(2)
        repository.delete(2)
        runCurrent()
        assertEquals(listOf(3L, 1L), repository.expenses.value?.map { it.id })
    }

    @Test
    fun `finds the expenses again after a restart`() = runTest {
        val first = repository()
        listOf("Bread", "Milk", "Apples").forEach { first.add(expense(it, "7.80")) }
        first.delete(2)
        runCurrent()

        val second = repository()
        runCurrent()
        assertEquals(listOf("Apples", "Bread"), second.labels())
        assertEquals(first.expenses.value, second.expenses.value)
    }

    @Test
    fun `warns once when the total goes over the budget`() = runTest {
        val repository = repository()
        repository.add(expense("Shoes", "60.00"))
        repository.add(expense("Shirt", "40.00"))
        runCurrent()
        assertEquals(emptyList<String>(), warnings)

        repository.add(expense("Bread", "0.01"))
        repository.add(expense("Milk", "7.80"))
        runCurrent()
        assertEquals(listOf("100.01"), warnings)
    }

    @Test
    fun `warns again only after the total came back within the budget`() = runTest {
        val repository = repository()
        listOf("100.00", "20.00", "5.00").forEach { repository.add(expense("Bread", it)) }
        repository.delete(3)
        repository.add(expense("Still over", "1.00"))
        runCurrent()
        assertEquals(listOf("120.00"), warnings)

        repository.delete(2)
        repository.delete(4)
        repository.add(expense("Over again", "0.50"))
        runCurrent()
        assertEquals(listOf("120.00", "100.50"), warnings)
    }

    @Test
    fun `does not warn again after a restart`() = runTest {
        repository().add(expense("Shoes", "150.00"))
        runCurrent()
        repository().add(expense("Bread"))
        runCurrent()
        assertEquals(listOf("150.00"), warnings)
    }
}
