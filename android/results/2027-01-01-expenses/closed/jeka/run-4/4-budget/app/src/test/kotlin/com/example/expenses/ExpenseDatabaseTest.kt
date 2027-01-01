package com.example.expenses

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Test
    fun `expenses are kept, the newest first, when the database is opened again`() = runBlocking {
        withDao { dao ->
            assertEquals(emptyList<Expense>(), dao.observeAll().first())
            dao.insert(Expense(label = "Bread", amount = BigDecimal("2.30")))
            dao.insert(Expense(label = "Taxi", amount = BigDecimal("18.00")))
            dao.insert(Expense(label = "Bread", amount = BigDecimal("2.30")))
        }
        withDao { dao ->
            val expenses = dao.observeAll().first()
            assertEquals(listOf("Bread", "Taxi", "Bread"), expenses.map { it.label })
            assertEquals(BigDecimal("18.00"), expenses[1].amount)
            dao.delete(expenses[0].id)
        }
        withDao { dao ->
            assertEquals(listOf("Taxi", "Bread"), dao.observeAll().first().map { it.label })
        }
    }

    @Test
    fun `goes over the budget once, then again after the total came back to it`() = runBlocking {
        withDao { dao ->
            suspend fun add(amount: String) = dao.add(Expense(label = "Taxi", amount = BigDecimal(amount))).goesOverBudget
            suspend fun deleteNewest() = dao.delete(dao.observeAll().first().first().id)

            assertEquals(false, add("100.00"))
            assertEquals(true, add("0.01"))
            assertEquals(false, add("5.00"))
            deleteNewest() // 100.01: still over
            assertEquals(false, add("5.00"))
            deleteNewest()
            deleteNewest() // 100.00
            assertEquals(true, add("2.00"))
        }
    }

    private suspend fun withDao(block: suspend (ExpenseDao) -> Unit) {
        val database = ExpenseDatabase.open(context)
        try {
            block(database.expenseDao())
        } finally {
            database.close()
        }
    }
}
