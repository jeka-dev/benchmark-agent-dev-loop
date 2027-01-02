package com.example.expenses

import android.content.Context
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

    private val context = ApplicationProvider.getApplicationContext<Context>()

    /** Each call opens the database file again, as a restart of the application does. */
    private fun <T> session(action: suspend (ExpenseDao) -> T): T {
        val database = ExpenseDatabase.open(context)
        try {
            return runBlocking { action(database.expenses()) }
        } finally {
            database.close()
        }
    }

    @Test
    fun `expenses survive a restart, the newest first`() {
        assertEquals(emptyList<Expense>(), session { it.newestFirst().first() })
        session {
            it.insert(Expense("Bread", BigDecimal("12.50")))
            it.insert(Expense("Milk", BigDecimal("7.8")))
            it.insert(Expense("Bread", BigDecimal("1")))
        }
        val saved = session { it.newestFirst().first() }
        assertEquals(
            listOf("Bread" to "1", "Milk" to "7.8", "Bread" to "12.50"),
            saved.map { it.label to it.amount.toPlainString() },
        )

        session { it.delete(saved.first().id) }
        assertEquals(saved.drop(1), session { it.newestFirst().first() })
    }
}
