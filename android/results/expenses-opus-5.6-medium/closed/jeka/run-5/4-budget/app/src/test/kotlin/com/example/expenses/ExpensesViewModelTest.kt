package com.example.expenses

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpensesViewModelTest {

    /** Answers at once, so the view model does everything before returning. */
    private class MemoryDao : ExpenseDao {
        val content = MutableStateFlow(emptyList<Expense>())
        private var lastId = 0L

        override fun newestFirst(): Flow<List<Expense>> = content
        override suspend fun insert(expense: Expense) {
            content.value = listOf(expense.copy(id = ++lastId)) + content.value
        }
        override suspend fun amounts() = content.value.map { it.amount }
        override suspend fun delete(id: Long) {
            content.value = content.value.filter { it.id != id }
        }
    }

    private val dao = MemoryDao()
    private val warnings = mutableListOf<String>()
    private val viewModel = ExpensesViewModel(dao) { warnings += it.toString() }

    @Test
    fun `warns once when the total goes over the budget, and again after it came back`() {
        viewModel.add("Hotel", "100")
        assertEquals(emptyList<String>(), warnings)
        viewModel.add("Coffee", "0.01")
        assertEquals(listOf("100.01"), warnings)
        viewModel.add("Taxi", "20")
        assertEquals(listOf("100.01"), warnings)

        // Still over the budget: 120.00
        viewModel.delete(dao.content.value.single { it.label == "Coffee" })
        viewModel.add("Bread", "1")
        assertEquals(listOf("100.01"), warnings)

        // Back to exactly 100.00
        listOf("Taxi", "Bread").forEach { label -> viewModel.delete(dao.content.value.single { it.label == label }) }
        assertEquals(listOf(BigDecimal("100.00")), dao.content.value.map { it.amount })
        viewModel.add("Tea", "3")
        assertEquals(listOf("100.01", "103.00"), warnings)
    }

    @Test
    fun `does not warn for an expense which is not valid`() {
        assertFalse(viewModel.add(" ", "500"))
        assertEquals(emptyList<String>(), warnings)
    }
}
