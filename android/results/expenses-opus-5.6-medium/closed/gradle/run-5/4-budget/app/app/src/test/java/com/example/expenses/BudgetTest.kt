package com.example.expenses

import java.io.File
import java.io.IOException
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BudgetTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val warnings = mutableListOf<String>()

    private fun open(path: String = "expenses.tsv") =
        ExpenseBook(ExpenseStore(File(folder.root, path))) { warnings += it.toPlainString() }

    private fun ExpenseBook.deleteNewest() = delete(expenses.first().id)

    @Test
    fun `goes over the budget only from a total within it`() {
        fun check(expected: Boolean, before: String, after: String) =
            assertEquals("$before to $after", expected, goesOverBudget(BigDecimal(before), BigDecimal(after)))
        check(false, "0", "99.99")
        check(false, "0", "100")
        check(false, "0", "100.00")
        check(true, "0", "100.01")
        check(true, "100.00", "100.01")
        check(false, "100.01", "100.02")
        check(false, "100.01", "100.00")
    }

    @Test
    fun `warns once, with the total`() {
        val book = open()
        book.add("Shoes", "60")
        book.add("Shirt", "40")
        assertEquals(emptyList<String>(), warnings)
        book.add("Gum", "0.01")
        assertEquals(listOf("100.01"), warnings)
        book.add("Bread", "2")
        assertEquals(listOf("100.01"), warnings)
    }

    @Test
    fun `warns again after the total came back to the budget`() {
        val book = open()
        book.add("Shoes", "100")
        book.add("Bread", "2")
        book.deleteNewest()
        book.add("Milk", "3")
        assertEquals(listOf("102.00", "103.00"), warnings)
    }

    @Test
    fun `does not warn again while a deletion leaves the total over the budget`() {
        val book = open()
        book.add("Shoes", "150")
        book.add("Bread", "2")
        book.deleteNewest()
        book.add("Milk", "3")
        assertEquals(listOf("150.00"), warnings)
    }

    @Test
    fun `does not warn again after a restart`() {
        open().add("Shoes", "150")
        open().add("Bread", "2")
        assertEquals(listOf("150.00"), warnings)
    }

    @Test
    fun `does not warn for an expense that is not added`() {
        open().add("Shoes", "150.123")
        assertThrows(IOException::class.java) { open("missing/expenses.tsv").add("Shoes", "150") }
        assertEquals(emptyList<String>(), warnings)
    }
}
