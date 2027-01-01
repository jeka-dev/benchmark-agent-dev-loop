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

    private fun <T> withDatabase(block: suspend (ExpenseDao) -> T): T {
        val database = ExpenseDatabase.open(context)
        try {
            return runBlocking { block(database.expenses()) }
        } finally {
            database.close()
        }
    }

    @Test
    fun expensesAreStillThereAfterReopening() {
        withDatabase { dao ->
            assertEquals(emptyList<Expense>(), dao.newestFirst().first())
            dao.insert(Expense(label = "Bread", amount = BigDecimal("2.30")))
            dao.insert(Expense(label = "Book", amount = BigDecimal("18.00")))
            dao.insert(Expense(label = "Bread", amount = BigDecimal("2.30")))
        }
        withDatabase { dao ->
            val expenses = dao.newestFirst().first()
            assertEquals(listOf("Bread", "Book", "Bread"), expenses.map { it.label })
            assertEquals(listOf("2.30", "18.00", "2.30"), expenses.map { it.amount.toString() })
            dao.delete(expenses.first().id)
        }
        withDatabase { dao ->
            assertEquals(listOf("Book", "Bread"), dao.newestFirst().first().map { it.label })
        }
    }
}
