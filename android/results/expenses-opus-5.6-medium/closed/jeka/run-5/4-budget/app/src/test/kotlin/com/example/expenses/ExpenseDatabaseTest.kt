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
    fun `expenses are kept, newest first, when the database is closed and opened again`() {
        withDatabase { dao ->
            assertEquals(emptyList<Expense>(), dao.newestFirst().first())
            dao.insert(Expense(label = "Bread", amount = BigDecimal("2.50")))
            dao.insert(Expense(label = "Taxi", amount = BigDecimal("17.80")))
            dao.insert(Expense(label = "Bread", amount = BigDecimal("99999999999999999999.99")))
        }
        val kept = withDatabase { it.newestFirst().first() }
        assertEquals(
            listOf("Bread" to "99999999999999999999.99", "Taxi" to "17.80", "Bread" to "2.50"),
            kept.map { it.label to it.amount.toString() },
        )

        withDatabase { it.delete(kept.first().id) }
        assertEquals(kept.drop(1), withDatabase { it.newestFirst().first() })
    }

    @Test
    fun `adding an expense gives the exact total`() = withDatabase { dao ->
        assertEquals(BigDecimal("0.10"), dao.add(Expense(label = "Bread", amount = BigDecimal("0.10"))))
        assertEquals(BigDecimal("0.30"), dao.add(Expense(label = "Taxi", amount = BigDecimal("0.20"))))
    }
}
