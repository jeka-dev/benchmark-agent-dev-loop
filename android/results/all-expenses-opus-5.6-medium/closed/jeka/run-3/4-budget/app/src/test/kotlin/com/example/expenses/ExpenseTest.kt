package com.example.expenses

import com.example.core.formatAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {

    private fun expensesOf(vararg entries: Pair<String, String>) =
        entries.fold(emptyList<Expense>()) { list, (label, amount) -> list.plusExpense(label, amount)!! }

    @Test
    fun `trims the label`() {
        assertEquals("Rye bread", expensesOf("  Rye bread " to "1").single().label)
    }

    @Test
    fun `refuses a blank label or an invalid amount`() {
        assertNull(emptyList<Expense>().plusExpense("", "1"))
        assertNull(emptyList<Expense>().plusExpense("   ", "1"))
        assertNull(emptyList<Expense>().plusExpense("Bread", "1.234"))
    }

    @Test
    fun `puts the newest first`() {
        assertEquals(listOf("C", "B", "A"), expensesOf("A" to "1", "B" to "2", "C" to "3").map { it.label })
    }

    @Test
    fun `deletes only the given expense, even when labels are the same`() {
        val expenses = expensesOf("Bread" to "1", "Bread" to "2", "Bread" to "3")
        val left = expenses.minusExpense(expenses[1].id)
        assertEquals(listOf("3.00 €", "1.00 €"), left.map { formatAmount(it.amount, '.') })
    }

    @Test
    fun `gives distinct ids after a deletion`() {
        val expenses = expensesOf("A" to "1", "B" to "2", "C" to "3")
        val changed = expenses.minusExpense(expenses[1].id).plusExpense("D", "4")!!
        assertEquals(3, changed.map { it.id }.toSet().size)
    }

    @Test
    fun `totals exactly to the cent`() {
        assertEquals("0.00 €", formatAmount(emptyList<Expense>().total(), '.'))
        assertEquals("20.30 €", formatAmount(expensesOf("A" to "12.50", "B" to "7.8").total(), '.'))
        assertEquals("100.00 €", formatAmount(List(1000) { Expense(it.toLong(), "x", BigDecimal("0.10")) }.total(), '.'))
        assertEquals(
            "99999999999999999999.02 €",
            formatAmount(expensesOf("A" to "99999999999999999999.01", "B" to "0.01").total(), '.'),
        )
    }
}
