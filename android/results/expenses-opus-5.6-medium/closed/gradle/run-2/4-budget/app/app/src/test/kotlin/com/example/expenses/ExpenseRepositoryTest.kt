package com.example.expenses

import com.example.core.formatAmount
import java.io.File
import java.util.Locale
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File
    private val warnings = mutableListOf<String>()

    @Before
    fun setUp() {
        file = File(folder.root, "expenses")
    }

    /** A new repository on the same file, as when the application starts. */
    private fun TestScope.start() = ExpenseRepository(ExpenseFile(file), this) { warnings += it.toPlainString() }

    private fun TestScope.shown(
        repository: ExpenseRepository,
        locale: Locale = Locale.ENGLISH,
    ): List<String> {
        advanceUntilIdle()
        return repository.expenses.value!!.map { "${it.label} ${formatAmount(it.amount, locale)}" }
    }

    @Test
    fun `is empty at first start`() = runTest {
        val repository = start()
        assertNull(repository.expenses.value)
        assertEquals(emptyList<String>(), shown(repository))
    }

    @Test
    fun `lists the newest first`() = runTest {
        val repository = start()
        assertTrue(repository.add(" Bread ", "12.5"))
        assertTrue(repository.add("Milk", "7.80"))
        assertEquals(listOf("Milk 7.80 €", "Bread 12.50 €"), shown(repository))
    }

    @Test
    fun `does nothing when the expense is not valid`() = runTest {
        val repository = start()
        assertFalse(repository.add(" ", "1"))
        assertFalse(repository.add("Bread", "0"))
        assertEquals(emptyList<String>(), shown(repository))
        assertFalse(file.exists())
    }

    @Test
    fun `deletes only the given expense`() = runTest {
        val repository = start()
        repeat(3) { repository.add("Bread", "${it + 1}") }
        advanceUntilIdle()
        val id = repository.expenses.value!![1].id
        repository.delete(id)
        repository.delete(id)
        assertEquals(listOf("Bread 3.00 €", "Bread 1.00 €"), shown(repository))
    }

    @Test
    fun `keeps the expenses after a restart`() = runTest {
        val first = start()
        val long = "x".repeat(70_000)
        first.add("Café 🥐\n\"crème\"", "3.05")
        first.add("Deleted", "1")
        first.add(long, "99999999999999999999.99")
        advanceUntilIdle()
        first.delete(first.expenses.value!![1].id)
        val before = shown(first)

        val second = start()
        assertEquals(before, shown(second))
        assertEquals(listOf("$long 99999999999999999999.99 €", "Café 🥐\n\"crème\" 3.05 €"), before)

        second.add("New", "2")
        assertEquals(listOf("New 2.00 €") + before, shown(second))
        assertEquals(3, second.expenses.value!!.distinctBy { it.id }.size)
    }

    @Test
    fun `an expense added before the file is read does not replace the saved ones`() = runTest {
        start().add("Old", "1")
        advanceUntilIdle()
        val repository = start()
        repository.add("New", "2")
        assertEquals(listOf("New 2.00 €", "Old 1.00 €"), shown(repository))
    }

    @Test
    fun `an interrupted write does not lose the saved expenses`() = runTest {
        start().add("Bread", "1")
        advanceUntilIdle()
        File(file.path + ".tmp").writeText("partial")
        val repository = start()
        repository.add("Milk", "2")
        assertEquals(listOf("Milk 2.00 €", "Bread 1.00 €"), shown(repository))
    }

    @Test
    fun `the expenses recorded in a language are right in the other one`() = runTest {
        val default = Locale.getDefault()
        try {
            Locale.setDefault(Locale.FRANCE)
            val french = start()
            french.add("Pain", "12,5")
            assertEquals(listOf("Pain 12,50 €"), shown(french, Locale.FRENCH))

            Locale.setDefault(Locale.US)
            val english = start()
            english.add("Milk", "7.80")
            assertEquals(listOf("Milk 7.80 €", "Pain 12.50 €"), shown(english))

            Locale.setDefault(Locale.FRANCE)
            assertEquals(listOf("Milk 7,80 €", "Pain 12,50 €"), shown(start(), Locale.FRENCH))
        } finally {
            Locale.setDefault(default)
        }
    }

    @Test
    fun `warns once when the total goes over the budget`() = runTest {
        val repository = start()
        repository.add("Shoes", "60")
        repository.add("Coat", "40")
        advanceUntilIdle()
        assertEquals(emptyList<String>(), warnings)

        repository.add("Bread", "0.01")
        repository.add("Milk", "5")
        repository.add("Bag", "200")
        advanceUntilIdle()
        assertEquals(listOf("100.01"), warnings)
    }

    @Test
    fun `warns again only when the total came back within the budget`() = runTest {
        val repository = start()
        fun delete(label: String) {
            advanceUntilIdle()
            repository.delete(repository.expenses.value!!.first { it.label == label }.id)
        }
        repository.add("Coat", "100")
        repository.add("Milk", "5")
        repository.add("Bread", "2")
        delete("Bread")
        repository.add("Cake", "8")
        advanceUntilIdle()
        assertEquals(listOf("105.00"), warnings)

        delete("Cake")
        delete("Milk")
        repository.add("Tea", "3,50")
        advanceUntilIdle()
        assertEquals(listOf("105.00", "103.50"), warnings)
    }

    @Test
    fun `does not warn again after a restart`() = runTest {
        start().add("Coat", "150")
        advanceUntilIdle()
        val repository = start()
        repository.add("Milk", "5")
        advanceUntilIdle()
        assertEquals(listOf("150.00"), warnings)
    }
}
