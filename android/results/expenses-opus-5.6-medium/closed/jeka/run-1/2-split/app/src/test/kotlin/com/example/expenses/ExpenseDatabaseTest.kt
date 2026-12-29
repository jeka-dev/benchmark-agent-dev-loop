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
    fun `expenses are kept when the database is reopened`() {
        withDatabase {
            assertEquals(emptyList<Expense>(), it.newestFirst().first())
            it.insert(Expense(label = "Bread", amount = BigDecimal("12.50")))
            it.insert(Expense(label = "Milk", amount = BigDecimal("0.10")))
            it.insert(Expense(label = "Eggs", amount = BigDecimal("3.00")))
            it.delete(it.newestFirst().first().single { e -> e.label == "Milk" }.id)
        }

        val kept = withDatabase { it.newestFirst().first() }

        assertEquals(
            listOf("Eggs" to BigDecimal("3.00"), "Bread" to BigDecimal("12.50")),
            kept.map { it.label to it.amount },
        )
    }
}
