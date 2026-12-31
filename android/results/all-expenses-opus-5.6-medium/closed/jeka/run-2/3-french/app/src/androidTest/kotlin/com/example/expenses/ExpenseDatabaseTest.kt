package com.example.expenses

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

private const val DATABASE_NAME = "test.db"

@RunWith(AndroidJUnit4::class)
class ExpenseDatabaseTest {

    private val context = ApplicationProvider.getApplicationContext<Context>()

    @Before
    @After
    fun deleteDatabase() {
        context.deleteDatabase(DATABASE_NAME)
    }

    private fun <T> withDatabase(block: suspend (ExpenseDao) -> T): T {
        val database = ExpenseDatabase.open(context, DATABASE_NAME)
        try {
            return runBlocking { block(database.expenseDao()) }
        } finally {
            database.close()
        }
    }

    @Test
    fun isEmptyThenKeepsExpensesOnceReopened() {
        assertEquals(emptyList<Expense>(), withDatabase { it.newestFirst().first() })

        withDatabase {
            it.insert(Expense(label = "Bread", amount = BigDecimal("12.50")))
            it.insert(Expense(label = "Milk", amount = BigDecimal("99999999999999999999.99")))
            it.insert(Expense(label = "Bread", amount = BigDecimal("7.80")))
        }
        val reopened = withDatabase { it.newestFirst().first() }
        assertEquals(
            listOf("Bread" to "7.80", "Milk" to "99999999999999999999.99", "Bread" to "12.50"),
            reopened.map { it.label to it.amount.toPlainString() },
        )

        withDatabase { it.delete(reopened.first().id) }
        assertEquals(reopened.drop(1), withDatabase { it.newestFirst().first() })
    }
}
