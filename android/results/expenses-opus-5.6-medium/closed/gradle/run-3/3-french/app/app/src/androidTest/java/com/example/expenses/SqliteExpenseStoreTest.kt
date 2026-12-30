package com.example.expenses

import android.content.Context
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
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext

    @Before
    @After
    fun deleteDatabase() {
        context.deleteDatabase(DATABASE)
    }

    @Test
    fun keepsTheExpensesWhenReopened() {
        val written = SqliteExpenseStore(context, DATABASE).use { store ->
            assertEquals(emptyList<Expense>(), store.loadAll())
            val bread = store.insert(NewExpense("L'été 🍞 \"%s\"", BigDecimal("12.50")))
            val milk = store.insert(NewExpense("Milk", BigDecimal("1.00")))
            val car = store.insert(NewExpense("Car", BigDecimal("99999999999999999999.99")))
            store.delete(milk.id)
            listOf(car, bread)
        }

        SqliteExpenseStore(context, DATABASE).use { assertEquals(written, it.loadAll()) }
    }

    private companion object {
        const val DATABASE = "test.db"
    }
}
