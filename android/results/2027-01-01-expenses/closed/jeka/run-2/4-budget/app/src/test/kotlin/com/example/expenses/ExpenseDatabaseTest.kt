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

@RunWith(AndroidJUnit4::class)
class ExpenseDatabaseTest {

    @Test
    fun `expenses are kept, newest first, when the database is opened again`() = runBlocking {
        withDatabase { dao ->
            assertEquals(emptyList<Expense>(), dao.observeNewestFirst().first())
            dao.insert(parseExpense("Bread", "12.5")!!)
            dao.insert(parseExpense("Milk", "7.80")!!)
            dao.insert(parseExpense("Bread", "99999999999999999999.99")!!)
        }
        withDatabase { dao ->
            val expenses = dao.observeNewestFirst().first()
            assertEquals(
                listOf("Bread 99999999999999999999.99", "Milk 7.80", "Bread 12.50"),
                expenses.map { "${it.label} ${it.amount}" },
            )
            dao.delete(expenses.first().id)
        }
        withDatabase { dao ->
            assertEquals(listOf("Milk", "Bread"), dao.observeNewestFirst().first().map { it.label })
        }
    }

    private suspend fun withDatabase(block: suspend (ExpenseDao) -> Unit) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val database = Room.databaseBuilder(context, ExpenseDatabase::class.java, "test.db").build()
        try {
            block(database.expenseDao())
        } finally {
            database.close()
        }
    }
}
