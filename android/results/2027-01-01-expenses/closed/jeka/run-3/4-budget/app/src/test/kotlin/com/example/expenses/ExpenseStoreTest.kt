package com.example.expenses

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseStoreTest {

    private fun <T> withDatabase(block: suspend (ExpenseDao) -> T): T {
        val database = ExpenseDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            return runBlocking { block(database.expenses()) }
        } finally {
            database.close()
        }
    }

    @Test
    fun `expenses are kept when the database is opened again, newest first`() {
        withDatabase {
            assertEquals(emptyList<Expense>(), it.newestFirst().first())
            it.insert(Expense("Bread", BigDecimal("12.5")))
            it.insert(Expense("Milk", BigDecimal("7.80")))
            it.insert(Expense("Bread", BigDecimal("1")))
        }
        withDatabase { dao ->
            val expenses = dao.newestFirst().first()
            assertEquals(listOf("Bread", "Milk", "Bread"), expenses.map { it.label })
            assertEquals(listOf("1", "7.80", "12.5").map(::BigDecimal), expenses.map { it.amount })
            dao.delete(expenses.first().id)
        }
        withDatabase { dao ->
            assertEquals(listOf("Milk", "Bread"), dao.newestFirst().first().map { it.label })
        }
    }

    @Test
    fun `tells when an expense makes the total go over the budget`() {
        withDatabase { assertNull(it.insertAndCheckBudget(Expense("Rent", BigDecimal("100")))) }
        withDatabase { assertEquals(BigDecimal("100.01"), it.insertAndCheckBudget(Expense("Gum", BigDecimal("0.01")))) }
        // Also when the app has been stopped in between.
        withDatabase { dao ->
            assertNull(dao.insertAndCheckBudget(Expense("Milk", BigDecimal("2"))))
            dao.newestFirst().first().filter { it.label != "Rent" }.forEach { dao.delete(it.id) }
            assertEquals(BigDecimal("105.5"), dao.insertAndCheckBudget(Expense("Tea", BigDecimal("5.5"))))
        }
    }
}
