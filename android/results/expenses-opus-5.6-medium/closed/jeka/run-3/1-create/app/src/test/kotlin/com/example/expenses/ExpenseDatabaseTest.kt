package com.example.expenses

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import java.math.BigDecimal

@RunWith(AndroidJUnit4::class)
class ExpenseDatabaseTest {
    private fun <T> withDatabase(block: suspend (ExpenseDao) -> T): T {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, "test.db").build()
        try {
            return runBlocking { block(database.expenses()) }
        } finally {
            database.close()
        }
    }

    @Test
    fun keepsTheExpensesWhenReopened() {
        withDatabase { dao ->
            assertEquals(emptyList<Expense>(), dao.newestFirst().first())
            dao.insert(Expense(label = "Bread", amount = BigDecimal("12.50")))
            dao.insert(Expense(label = "Bread", amount = BigDecimal("99999999999999999999.99")))
            dao.insert(Expense(label = "Milk", amount = BigDecimal("0.10")))
            dao.delete(dao.newestFirst().first().last().id)
        }
        val reopened = withDatabase { it.newestFirst().first() }
        assertEquals(
            listOf("Milk" to BigDecimal("0.10"), "Bread" to BigDecimal("99999999999999999999.99")),
            reopened.map { it.label to it.amount },
        )
    }
}
