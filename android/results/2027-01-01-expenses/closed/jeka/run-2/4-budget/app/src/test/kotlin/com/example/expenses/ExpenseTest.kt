package com.example.expenses

import com.example.core.formatAmount
import java.math.BigDecimal
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseTest {

    @Test
    fun `trims the label`() {
        assertEquals(Expense(label = "Rye bread", amount = BigDecimal("3.20")), parseExpense("  Rye bread ", "3.2"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "1"))
        assertNull(parseExpense("   ", "1"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact to the cent`() {
        assertEquals("0.00 €", formatAmount(emptyList<Expense>().total(), Locale.ENGLISH))
        assertEquals("20.30 €", totalOf("12.50", "7.8"))
        assertEquals("100.00 €", totalOf(*Array(1000) { "0.10" }))
        assertEquals("100000000000000000000.00 €", totalOf("99999999999999999999.99", "0.01"))
    }

    private fun totalOf(vararg amounts: String) =
        formatAmount(amounts.map { parseExpense("x", it)!! }.total(), Locale.ENGLISH)
}
