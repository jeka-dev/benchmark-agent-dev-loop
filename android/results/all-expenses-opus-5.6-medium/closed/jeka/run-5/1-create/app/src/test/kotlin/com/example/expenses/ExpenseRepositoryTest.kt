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

    /** Opens the database file as a new start of the application does, and closes it at the end. */
    private fun session(block: suspend (ExpenseRepository) -> Unit) {
        val database = ExpenseDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            runBlocking { block(ExpenseRepository(database.expenseDao())) }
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
}
