package com.example.expenses

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.core.formatAmount
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExpenseStoreTest {

    @Test
    fun expensesSurviveARestart() {
        withDatabase {
            assertEquals(emptyList<Expense>(), newestFirst().first())
            add(parseExpense("Bread", "12,5")!!)
            add(parseExpense("Milk", "7,80")!!)
            add(parseExpense("Bread", "0.01")!!)
            delete(newestFirst().first()[1].id)
        }
        withDatabase {
            assertEquals(
                listOf("Bread" to "0.01 €", "Bread" to "12.50 €"),
                newestFirst().first().map { it.label to formatAmount(it.amount, ".") },
            )
        }
    }

    /** Opens the database file as a start of the application does, then closes it. */
    private fun withDatabase(block: suspend ExpenseDao.() -> Unit) {
        val database = ExpenseDatabase.open(ApplicationProvider.getApplicationContext())
        try {
            runBlocking { database.expenses().block() }
        } finally {
            database.close()
        }
    }
}
