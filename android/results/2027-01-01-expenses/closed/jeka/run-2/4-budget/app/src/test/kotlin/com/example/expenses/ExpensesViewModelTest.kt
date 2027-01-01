package com.example.expenses

import android.content.Context
import android.os.Looper
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.math.BigDecimal
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class ExpensesViewModelTest {

    private val database = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        ExpenseDatabase::class.java,
    ).build()
    private val dao = database.expenseDao()
    private val warnings = mutableListOf<BigDecimal>()
    private val viewModel = ExpensesViewModel(dao) { warnings += it }

    @After
    fun close() = database.close()

    @Test
    fun `warns once, until the total comes back to the budget`() {
        add("Rent", "100", total = "100.00")
        add("Tea", "0.01", total = "100.01")
        add("Milk", "5", total = "105.01")
        delete("Milk", total = "100.01") // still over
        add("Jam", "2", total = "102.01")
        delete("Tea", total = "102.00")
        delete("Jam", total = "100.00") // back to exactly the budget
        add("Cake", "3", total = "103.00")

        waitUntil { warnings.size >= 2 }
        assertEquals(listOf(BigDecimal("100.01"), BigDecimal("103.00")), warnings)
    }

    private fun add(label: String, amount: String, total: String) {
        assertTrue(viewModel.add(label, amount))
        waitUntil { expenses().total().compareTo(BigDecimal(total)) == 0 }
    }

    private fun delete(label: String, total: String) {
        viewModel.delete(expenses().first { it.label == label })
        waitUntil { expenses().total().compareTo(BigDecimal(total)) == 0 }
    }

    private fun expenses() = runBlocking { dao.observeNewestFirst().first() }

    private fun waitUntil(condition: () -> Boolean) {
        val end = System.nanoTime() + 5_000_000_000
        while (!condition()) {
            check(System.nanoTime() < end) { "Timeout" }
            Thread.sleep(5)
            shadowOf(Looper.getMainLooper()).idle()
        }
        shadowOf(Looper.getMainLooper()).idle()
    }
}
