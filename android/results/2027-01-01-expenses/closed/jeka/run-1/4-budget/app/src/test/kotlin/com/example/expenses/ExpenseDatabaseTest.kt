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

    @Test
    fun goesOverTheBudgetAgainOnlyAfterComingBackWithinIt() {
        withDatabase { dao ->
            suspend fun add(amount: String) =
                dao.add(Expense(label = "x", amount = BigDecimal(amount))).goesOverBudget

            suspend fun deleteNewest() = dao.delete(dao.newestFirst().first().first().id)

            assertEquals(false, add("60.00"))
            assertEquals(false, add("40.00")) // 100.00
            assertEquals(true, add("0.01"))
            assertEquals(false, add("5.00"))
            deleteNewest() // 100.01: still over
            assertEquals(false, add("5.00"))
            deleteNewest()
            deleteNewest() // 100.00
            assertEquals(true, add("7.00"))
            assertEquals(BigDecimal("107.00"), totalOf(dao.all()))
        }
    }
}
