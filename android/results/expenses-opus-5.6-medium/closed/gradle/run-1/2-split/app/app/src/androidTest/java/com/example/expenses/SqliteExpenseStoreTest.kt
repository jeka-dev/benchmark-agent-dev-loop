package com.example.expenses

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.core.Money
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
    fun clean() {
        context.deleteDatabase(NAME)
    }

    @Test
    fun keepsTheExpensesOnceReopened() {
        val huge = Money.parse("100000000000000000000000000.01")!!
        val expected = SqliteExpenseStore(context, NAME).use { store ->
            assertEquals(emptyList<Expense>(), store.load())
            val bread = store.insert("Bread", Money.parse("12.50")!!)
            val milk = store.insert("Milk", Money.parse("7.80")!!)
            val odd = store.insert("L'été 🥐 \"%s\"; --", huge)
            store.delete(milk.id)
            listOf(odd, bread)
        }

        SqliteExpenseStore(context, NAME).use { assertEquals(expected, it.load()) }
    }

    private companion object {
        const val NAME = "test.db"
    }
}
