package com.example.expenses

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.math.BigDecimal
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SqliteExpenseStoreTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val fileName = "store-test.db"

    @Before
    @After
    fun deleteDatabase() {
        context.deleteDatabase(fileName)
    }

    private fun <T> withStore(block: (ExpenseStore) -> T): T =
        SqliteExpenseStore(context, fileName).use(block)

    @Test
    fun expensesSurviveReopening() {
        val big = BigDecimal("99999999999999999999.99")
        val (first, second, third) = withStore { store ->
            assertEquals(emptyList<Expense>(), store.load())
            listOf(
                store.add(NewExpense("L'été 🥖 \"x\"", big)),
                store.add(NewExpense("Milk", BigDecimal("7.80"))),
                store.add(NewExpense("Tea", BigDecimal("0.10"))),
            )
        }
        withStore { store ->
            assertEquals(listOf(third, second, first), store.load())
            store.delete(second.id)
        }
        assertEquals(listOf(third, first), withStore { it.load() })
    }
}
