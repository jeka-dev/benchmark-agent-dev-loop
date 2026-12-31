package com.example.expenses

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseRepositoryTest {

    /** The totals given when the budget is exceeded. */
    private val warnings = mutableListOf<BigDecimal>()

    /** Opens the database file as a new start of the application does, and closes it at the end. */
    private fun session(block: suspend (ExpenseRepository) -> Unit) {
        val database = ExpenseDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            runBlocking { block(ExpenseRepository(database.expenseDao(), warnings::add)) }
        } finally {
            database.close()
        }
    }

    private suspend fun ExpenseRepository.labels() = expenses.first().map { it.label }

    @Test
    fun `is empty at first start`() = session { assertEquals(emptyList<String>(), it.labels()) }

    @Test
    fun `keeps the expenses after a restart, the newest first`() {
        session { repository ->
            (1..20).map { repository.add(NewExpense("Expense $it", BigDecimal("$it.10"))) }.joinAll()
        }
        session { repository ->
            assertEquals((20 downTo 1).map { "Expense $it" }, repository.labels())
            assertEquals(BigDecimal("20.10"), repository.expenses.first().first().amount)
        }
    }

    @Test
    fun `deletes only the given expense, even when another one is identical`() {
        session { repository ->
            repeat(2) { repository.add(NewExpense("Bread", BigDecimal("2.50"))).join() }
            val (newest, oldest) = repository.expenses.first()
            repository.delete(newest).join()
            assertEquals(listOf(oldest), repository.expenses.first())
        }
        session { assertEquals(listOf("Bread"), it.labels()) }
    }

    private suspend fun ExpenseRepository.addAmount(amount: String) =
        add(NewExpense("Expense of $amount", BigDecimal(amount))).join()

    private fun assertWarnings(vararg totals: String) = assertEquals(totals.map(::BigDecimal), warnings)

    @Test
    fun `warns once when the budget is exceeded, even after a restart`() {
        session {
            it.addAmount("60.00")
            it.addAmount("40.00")
            assertWarnings()
            it.addAmount("0.01")
            assertWarnings("100.01")
            it.addAmount("5.00")
        }
        session { it.addAmount("5.00") }
        assertWarnings("100.01")
    }

    @Test
    fun `warns again when the total came back to the budget in between`() = session {
        it.addAmount("100.00")
        it.addAmount("20.00")
        it.addAmount("10.00")
        assertWarnings("120.00")

        // Still over the budget: 110.00
        it.delete(it.expenses.first()[1]).join()
        it.addAmount("1.00")
        assertWarnings("120.00")

        // Exactly 100.00
        repeat(2) { _ -> it.delete(it.expenses.first().first()).join() }
        it.addAmount("3.00")
        assertWarnings("120.00", "103.00")
    }

    @Test
    fun `warns once when expenses are added at the same time`() = session { repository ->
        List(20) { repository.add(NewExpense("Expense", BigDecimal("30.00"))) }.joinAll()
        assertWarnings("120.00")
    }
}
