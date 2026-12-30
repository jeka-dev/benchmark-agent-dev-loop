package com.example.expenses

import com.example.core.formatAmount
import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ExpenseRulesTest {

    @Test
    fun `trims the label`() {
        assertEquals(NewExpense("Rye bread", BigDecimal("2.30")), parseExpense("  Rye bread ", "2.3"))
    }

    @Test
    fun `rejects a blank label or an invalid amount`() {
        assertNull(parseExpense("", "12"))
        assertNull(parseExpense(" \t ", "12"))
        assertNull(parseExpense("Bread", "0"))
    }

    @Test
    fun `total is exact to the cent`() {
        fun expenses(vararg amounts: String) = amounts.map { Expense(label = "x", amount = BigDecimal(it)) }

        assertEquals("0.00 €", formatAmount(total(emptyList()), "."))
        assertEquals("20.30 €", formatAmount(total(expenses("12.50", "7.80")), "."))
        assertEquals("100.00 €", formatAmount(total(expenses(*Array(1000) { "0.10" })), "."))
        assertEquals("90071992547409.94 €", formatAmount(total(expenses("90071992547409.93", "0.01")), "."))
    }
}
