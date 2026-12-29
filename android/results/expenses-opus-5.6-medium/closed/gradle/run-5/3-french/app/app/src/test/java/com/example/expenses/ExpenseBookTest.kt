package com.example.expenses

import com.example.core.formatAmount
import java.io.File
import java.io.IOException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ExpenseBookTest {
    @get:Rule
    val folder = TemporaryFolder()

    private lateinit var file: File

    @Before
    fun setUp() {
        file = File(folder.root, "expenses.tsv")
    }

    /** A book as the application opens it when it starts. */
    private fun open() = ExpenseBook(ExpenseStore(file))

    private fun ExpenseBook.labels() = expenses.map { it.label }

    private fun ExpenseBook.formattedTotal() = formatAmount(expenses.total(), ".")

    @Test
    fun `is empty at first start`() {
        assertEquals(emptyList<Expense>(), open().expenses)
        assertEquals("0.00 €", open().formattedTotal())
    }

    @Test
    fun `adds the newest first, with a trimmed label`() {
        val book = open()
        assertTrue(book.add("  Bread ", "12.5"))
        assertTrue(book.add("Olive oil", "7.80"))
        assertEquals(listOf("Olive oil", "Bread"), book.labels())
        assertEquals("20.30 €", book.formattedTotal())
    }

    @Test
    fun `ignores a blank label or an invalid amount`() {
        val book = open()
        assertFalse(book.add("", "1"))
        assertFalse(book.add("   ", "1"))
        assertFalse(book.add("Bread", "0"))
        assertFalse(book.add("Bread", "1.234"))
        assertEquals(emptyList<Expense>(), book.expenses)
    }

    @Test
    fun `total is exact`() {
        val book = open()
        repeat(100) { book.add("Cents", "0.10") }
        book.add("Large", "99999999999999999999.99")
        book.add("Cent", "0.01")
        assertEquals("100000000000000000010.00 €", book.formattedTotal())
    }

    @Test
    fun `deletes only the given expense among identical ones`() {
        val book = open()
        repeat(3) { book.add("Bread", "1") }
        val (newest, middle, oldest) = book.expenses
        book.delete(middle.id)
        assertEquals(listOf(newest, oldest), book.expenses)
    }

    @Test
    fun `finds the same expenses after a restart`() {
        val labels = listOf("Bread", "Café ☕ 🥐", "tab\there", "line\nbreak", "back\\slash \\n", "cr\rcr")
        val book = open()
        labels.forEach { assertTrue(book.add(it, "1.10")) }
        assertEquals(labels.reversed(), book.labels())

        val reopened = open()
        assertEquals(book.expenses, reopened.expenses)

        reopened.delete(reopened.expenses.first().id)
        reopened.add("After", "2")
        assertEquals(reopened.expenses, open().expenses)
        assertEquals(labels.size, reopened.expenses.distinctBy { it.id }.size)
    }

    @Test
    fun `finds the same amounts whatever the separator they were typed with`() {
        val book = open()
        book.add("Bread", "12,5")
        book.add("Milk", "7.80")
        assertEquals(book.expenses, open().expenses)
        assertEquals("20.30 €", open().formattedTotal())
        assertEquals("2\t7.80\tMilk\n1\t12.50\tBread\n", file.readText())
    }

    @Test
    fun `changes nothing when saving fails`() {
        val book = ExpenseBook(ExpenseStore(File(folder.root, "missing/expenses.tsv")))
        assertThrows(IOException::class.java) { book.add("Bread", "1") }
        assertEquals(emptyList<Expense>(), book.expenses)
    }

    @Test
    fun `sets an unreadable file aside`() {
        file.writeText("not an expense")
        assertEquals(emptyList<Expense>(), open().expenses)
        assertEquals("not an expense", File(folder.root, "expenses.tsv.corrupt").readText())
    }
}
