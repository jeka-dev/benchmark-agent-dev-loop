package com.example.expenses

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], application = Application::class)
class ExpenseDatabaseTest {

    @Test
    fun `the expenses are still there when the database is opened again`() = runBlocking {
        withDao { dao ->
            assertEquals(emptyList<Expense>(), dao.observeNewestFirst().first())
            dao.insert(Expense(label = "Bread", amount = BigDecimal("0.10")))
            dao.insert(Expense(label = "Milk", amount = BigDecimal("99999999999999999999.99")))
            dao.insert(Expense(label = "Tea", amount = BigDecimal("4.00")))
        }
        withDao { dao ->
            val expenses = dao.observeNewestFirst().first()
            assertEquals(listOf("Tea", "Milk", "Bread"), expenses.map { it.label })
            assertEquals(listOf("4.00", "99999999999999999999.99", "0.10"), expenses.map { "${it.amount}" })
            dao.delete(expenses[1].id)
        }
        withDao { dao ->
            assertEquals(listOf("Tea", "Bread"), dao.observeNewestFirst().first().map { it.label })
        }
    }

    private suspend fun withDao(action: suspend (ExpenseDao) -> Unit) {
        val database = ExpenseDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            action(database.expenseDao())
        } finally {
            database.close()
        }
    }
}
